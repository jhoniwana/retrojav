package collider.patch;

import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.stream.Stream;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.ClassVisitor;
import org.objectweb.asm.ClassWriter;
import org.objectweb.asm.FieldVisitor;
import org.objectweb.asm.MethodVisitor;
import org.objectweb.asm.Opcodes;

/**
 * Parchea el bytecode del juego para el port web (TeaVM):
 *
 * 1. Redirección de llamadas:
 *  - Class.getResourceAsStream(...) -> collider.web.Res.get(classObj, name)
 *  - System.getProperty(name)        -> collider.web.Sys.prop(name)
 *  - System.exit(code)               -> collider.web.Sys.exit(code)
 *
 * 2. Renombrado de campos con nombres duplicados. El ofuscador del juego
 *    genera clases con varios campos del MISMO nombre (distinto descriptor)
 *    y campos que comparten nombre con métodos; el modelo de nombres de
 *    TeaVM (global ClassName_campo / propiedad JS) los fusiona y rompe.
 *    Cada campo conflictivo recibe un sufijo único determinista, y todas
 *    las referencias (get/putfield/static, con resolución de jerarquía)
 *    se actualizan en todo el juego.
 */
public final class PatchGame {

    static int patchedCalls = 0;
    static int classCount = 0;
    static int renamedFields = 0;

    /** superclase de cada clase del juego (para resolver refs de campos). */
    static final Map<String, String> SUPERS = new HashMap<>();

    /** owner -> lista de campos propios (nombre, descriptor, esEstático). */
    static final Map<String, List<FieldInfo>> FIELDS = new HashMap<>();

    /** owner -> conjunto de nombres de método. */
    static final Map<String, Set<String>> METHODS = new HashMap<>();

    /** clave "owner|nombre|desc" -> nuevo nombre (sólo renombrados). */
    static final Map<String, String> RENAME_MAP = new HashMap<>();

    static final class FieldInfo {
        final String name;
        final String desc;
        final boolean isStatic;

        FieldInfo(String name, String desc, boolean isStatic) {
            this.name = name;
            this.desc = desc;
            this.isStatic = isStatic;
        }
    }

    public static void main(String[] args) throws Exception {
        if (args.length < 2) {
            System.err.println("uso: PatchGame <gameClassDir> <outDir>");
            System.exit(2);
        }
        Path inDir = Paths.get(args[0]);
        Path outDir = Paths.get(args[1]);
        Files.createDirectories(outDir);

        List<Path> classes = new ArrayList<>();
        try (Stream<Path> paths = Files.walk(inDir)) {
            paths.filter(p -> p.toString().endsWith(".class")).forEach(classes::add);
        }

        // ---- pasada 1: inventario de campos/métodos + plan de renombrado ----
        for (Path p : classes) {
            byte[] src = Files.readAllBytes(p);
            new ClassReader(src).accept(new InventoryScanner(), 0);
        }
        planRenames();

        // ---- pasada 2: parchear ----
        for (Path p : classes) {
            byte[] src = Files.readAllBytes(p);
            byte[] out;
            try {
                out = patch(src);
            } catch (RuntimeException e) {
                throw new RuntimeException("error en " + p, e);
            }
            Path rel = inDir.relativize(p);
            Path dst = outDir.resolve(rel.toString());
            Files.createDirectories(dst.getParent());
            try (java.io.FileOutputStream fos = new java.io.FileOutputStream(dst.toFile())) {
                fos.write(out);
            }
            classCount++;
        }
        System.out.println("[patch] clases=" + classCount + " llamadas parcheadas=" + patchedCalls
                + " campos renombrados=" + renamedFields);
    }

    // ================= inventario =================

    static final class InventoryScanner extends ClassVisitor {
        String owner;
        final List<FieldInfo> fields = new ArrayList<>();
        final Set<String> methods = new HashSet<>();

        InventoryScanner() {
            super(Opcodes.ASM9);
        }

        @Override
        public void visit(int version, int access, String name, String signature,
                          String superName, String[] interfaces) {
            owner = name;
            SUPERS.put(name, superName);
        }

        @Override
        public FieldVisitor visitField(int access, String name, String descriptor,
                                       String signature, Object value) {
            fields.add(new FieldInfo(name, descriptor, (access & Opcodes.ACC_STATIC) != 0));
            return null;
        }

        @Override
        public MethodVisitor visitMethod(int access, String name, String descriptor,
                                         String signature, String[] exceptions) {
            methods.add(name);
            return null;
        }

        @Override
        public void visitEnd() {
            FIELDS.put(owner, fields);
            METHODS.put(owner, methods);
        }
    }

    /**
     * Reglas de renombrado (colisiones ilegales en Java fuente que TeaVM no
     * soporta):
     *  R1: dos o más campos con el mismo nombre en la misma clase
     *      (con igual o distinto descriptor, estáticos o no) -> renombrar TODOS.
     *  R2: campo estático cuyo nombre coincide con un método de la clase
     *      (ambos generan el global Clase_nombre en TeaVM) -> renombrar el campo.
     */
    static void planRenames() {
        for (Map.Entry<String, List<FieldInfo>> e : FIELDS.entrySet()) {
            String owner = e.getKey();
            Set<String> methods = METHODS.getOrDefault(owner, new HashSet<>());
            Map<String, List<FieldInfo>> byName = new HashMap<>();
            for (FieldInfo f : e.getValue()) {
                byName.computeIfAbsent(f.name, k -> new ArrayList<>()).add(f);
            }
            for (Map.Entry<String, List<FieldInfo>> fe : byName.entrySet()) {
                String name = fe.getKey();
                List<FieldInfo> group = fe.getValue();
                boolean dup = group.size() > 1;
                for (FieldInfo f : group) {
                    boolean conflict = dup || (f.isStatic && methods.contains(name));
                    if (conflict) {
                        String suffix = String.valueOf(Math.abs(f.desc.hashCode() % 100000));
                        RENAME_MAP.put(owner + "|" + name + "|" + f.desc, name + "$" + suffix);
                    }
                }
            }
        }
        int total = 0;
        for (Map.Entry<String, String> e : RENAME_MAP.entrySet()) {
            total++;
        }
        System.out.println("[patch] plan de renombrado: " + total + " campos");
    }

    /** Resuelve el nombre nuevo de una referencia de campo (subiendo por la jerarquía). */
    static String resolve(String owner, String name, String desc) {
        String c = owner;
        int depth = 0;
        while (c != null && depth++ < 20) {
            String renamed = RENAME_MAP.get(c + "|" + name + "|" + desc);
            if (renamed != null) return renamed;
            List<FieldInfo> flds = FIELDS.get(c);
            if (flds != null) {
                for (FieldInfo f : flds) {
                    if (f.name.equals(name) && f.desc.equals(desc)) return name;
                }
            }
            c = SUPERS.get(c);
        }
        return name;
    }

    // ================= parcheo =================

    static byte[] patch(byte[] src) {
        try {
            return patchWithFlags(src, 0);
        } catch (RuntimeException e) {
            // algunas clases Java 1.1 confunden al copiador de frames de ASM;
            // con COMPUTE_MAXS los frames se ignoran (no existen en major 45)
            return patchWithFlags(src, ClassWriter.COMPUTE_MAXS);
        }
    }

    static byte[] patchWithFlags(byte[] src, int writerFlags) {
        ClassReader cr = new ClassReader(src);
        ClassWriter cw = new ClassWriter(cr, writerFlags);
        cr.accept(new ClassVisitor(Opcodes.ASM9, cw) {
            String owner;

            @Override
            public void visit(int version, int access, String name, String signature,
                              String superName, String[] interfaces) {
                owner = name;
                super.visit(version, access, name, signature, superName, interfaces);
            }

            @Override
            public FieldVisitor visitField(int access, String name, String descriptor,
                                           String signature, Object value) {
                String renamed = resolve(owner, name, descriptor);
                if (!renamed.equals(name)) renamedFields++;
                return super.visitField(access, renamed, descriptor, signature, value);
            }

            @Override
            public MethodVisitor visitMethod(int access, String name, String descriptor,
                                             String signature, String[] exceptions) {
                MethodVisitor mv = super.visitMethod(access, name, descriptor, signature, exceptions);
                return new MethodVisitor(Opcodes.ASM9, mv) {
                    @Override
                    public void visitFieldInsn(int opcode, String fowner, String fname,
                                               String fdesc) {
                        String renamed = resolve(fowner, fname, fdesc);
                        super.visitFieldInsn(opcode, fowner, renamed, fdesc);
                    }

                    @Override
                    public void visitMethodInsn(int opcode, String owner2, String mname,
                                                String descriptor2, boolean isInterface) {
                        if (opcode == Opcodes.INVOKEVIRTUAL
                                && owner2.equals("java/lang/Class")
                                && mname.equals("getResourceAsStream")
                                && descriptor2.equals("(Ljava/lang/String;)Ljava/io/InputStream;")) {
                            patchedCalls++;
                            super.visitMethodInsn(Opcodes.INVOKESTATIC, "collider/web/Res", "get",
                                    "(Ljava/lang/Object;Ljava/lang/String;)Ljava/io/InputStream;", false);
                            return;
                        }
                        if (opcode == Opcodes.INVOKESTATIC
                                && owner2.equals("java/lang/System")
                                && mname.equals("getProperty")
                                && descriptor2.equals("(Ljava/lang/String;)Ljava/lang/String;")) {
                            patchedCalls++;
                            super.visitMethodInsn(Opcodes.INVOKESTATIC, "collider/web/Sys", "prop",
                                    "(Ljava/lang/String;)Ljava/lang/String;", false);
                            return;
                        }
                        if (opcode == Opcodes.INVOKESTATIC
                                && owner2.equals("java/lang/System")
                                && mname.equals("exit")
                                && descriptor2.equals("(I)V")) {
                            patchedCalls++;
                            super.visitMethodInsn(Opcodes.INVOKESTATIC, "collider/web/Sys", "exit",
                                    "(I)V", false);
                            return;
                        }
                        // J2ME busy-waits ("while (...) Thread.yield();") deadlock under
                        // TeaVM's virtual clock: turn yield into a 1ms sleep so the
                        // scheduler advances time and other threads can run.
                        if (opcode == Opcodes.INVOKESTATIC
                                && owner2.equals("java/lang/Thread")
                                && mname.equals("yield")
                                && descriptor2.equals("()V")) {
                            patchedCalls++;
                            super.visitMethodInsn(Opcodes.INVOKESTATIC, "collider/web/Sys", "yield",
                                    "()V", false);
                            return;
                        }
                        super.visitMethodInsn(opcode, owner2, mname, descriptor2, isInterface);
                    }
                };
            }
        }, 0);
        return cw.toByteArray();
    }
}
