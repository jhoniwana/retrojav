package collider.patch;

import org.objectweb.asm.ClassReader;
import org.objectweb.asm.ClassVisitor;
import org.objectweb.asm.MethodVisitor;
import org.objectweb.asm.Opcodes;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.Enumeration;
import java.util.HashMap;
import java.util.Map;
import java.util.jar.JarEntry;
import java.util.jar.JarFile;
import java.util.jar.JarOutputStream;

/**
 * Corrige un bug del juego ORIGINAL: las manos en primera persona.
 *
 * HeroCraft construye la mano izquierda (y la mano "mágica" izquierda) con
 *   ai = Image.createImage(ag, 0, 0, w, h, 2)   // 2 = ROT180
 * lo que dibuja el puño PATAS ARRIBA (rotado 180 grados) en la esquina
 * inferior izquierda. El transform correcto para convertir la mano derecha
 * en mano izquierda es 4 = TRANS_MIRROR (espejo horizontal), como en
 * cualquier FPS.
 *
 * Este parche reescribe el bytecode: en la clase "r", cada llamada a
 * Image.createImage(Image,IIIII) cuyo argumento transform sea la constante 2
 * Y cuya imagen fuente sea el campo estatico "ag" (hand_free) o "ah"
 * (hand_magic), pasa a usar la constante 4 (MIRROR). El resto de sitios con
 * ROT180 (flechas, barras de HUD: aX/N/Z) son casi simetricos y se dejan
 * intactos.
 *
 * Uso: FixHands <dir-de-clases|jar> [dir-de-clases|jar-salida]
 */
public final class FixHands {

    static int fixedSites = 0;

    /** sitios esperados: mano libre + mano mágica, en 3 bloques de carga cada una */
    static final int EXPECTED_SITES = 6;

    public static void main(String[] args) throws Exception {
        if (args.length < 1) {
            System.err.println("uso: FixHands <classes-dir|jar> [salida]");
            System.err.println("  idempotente: sobre un juego ya corregido no cambia nada");
            System.exit(2);
        }
        Path in = Paths.get(args[0]);
        Path out = args.length > 1 ? Paths.get(args[1]) : in;
        if (Files.isDirectory(in)) {
            patchClassFile(in.resolve("r.class"), out.resolve("r.class"));
        } else {
            patchJar(in, out);
        }
        System.out.println("[fixhands] sitios corregidos (2->4): " + fixedSites);
        if (fixedSites == EXPECTED_SITES) {
            System.out.println("[fixhands] OK: " + EXPECTED_SITES + " sitios parcheados (mano izquierda corregida)");
        } else if (fixedSites == 0) {
            System.out.println("[fixhands] 0 sitios: el juego ya estaba corregido (o no es el jar esperado); no se modifica nada");
        } else {
            System.err.println("[fixhands] AVISO: se esperaban " + EXPECTED_SITES
                    + " sitios y se encontraron " + fixedSites + "; no se emitió un jar fiable");
            System.exit(1);
        }
    }

    static void patchJar(Path in, Path out) throws Exception {
        Map<String, byte[]> content = new HashMap<>();
        try (JarFile jar = new JarFile(in.toFile())) {
            Enumeration<JarEntry> en = jar.entries();
            while (en.hasMoreElements()) {
                JarEntry e = en.nextElement();
                if (e.isDirectory()) continue;
                byte[] data = read(jar.getInputStream(e));
                if (e.getName().equals("r.class")) {
                    data = patch(data);
                }
                content.put(e.getName(), data);
            }
        }
        try (JarOutputStream jos = new JarOutputStream(new FileOutputStream(out.toFile()))) {
            for (Map.Entry<String, byte[]> e : content.entrySet()) {
                JarEntry je = new JarEntry(e.getKey());
                jos.putNextEntry(je);
                jos.write(e.getValue());
                jos.closeEntry();
            }
        }
    }

    static void patchClassFile(Path in, Path out) throws Exception {
        byte[] data = Files.readAllBytes(in);
        byte[] res = patch(data);
        Files.createDirectories(out.getParent());
        try (FileOutputStream fos = new FileOutputStream(out.toFile())) {
            fos.write(res);
        }
    }

    static byte[] read(InputStream is) throws Exception {
        ByteArrayOutputStream bos = new ByteArrayOutputStream();
        byte[] buf = new byte[8192];
        int n;
        while ((n = is.read(buf)) > 0) bos.write(buf, 0, n);
        return bos.toByteArray();
    }

    static byte[] patch(byte[] src) {
        ClassReader cr = new ClassReader(src);
        final org.objectweb.asm.ClassWriter cw = new org.objectweb.asm.ClassWriter(cr, 0);
        cr.accept(new ClassVisitor(Opcodes.ASM9, cw) {
            @Override
            public MethodVisitor visitMethod(int access, String name, String descriptor,
                                             String signature, String[] exceptions) {
                MethodVisitor outer = super.visitMethod(access, name, descriptor, signature, exceptions);
                return new HandMethodPatcher(outer);
            }
        }, 0);
        return cw.toByteArray();
    }

    /**
     * Sigue la pista del ultimo GETSTATIC de un campo Image de la clase r
     * (la fuente de createImage). Cuando la llamada a createImage usa la
     * constante 2 con fuente ag/ah, emite 4 en su lugar.
     *
     * El iconst_2 retenido se libera ANTES de cualquier otra visita que emita
     * codigo o cierre el metodo; asi el orden del bytecode nunca se altera
     * salvo en los 6 sitios objetivo (donde iconst_2 e invokestatic son
     * adyacentes).
     */
    static final class HandMethodPatcher extends MethodVisitor {
        String lastImageField = null;
        boolean pendingIconst2 = false;

        HandMethodPatcher(MethodVisitor mv) {
            super(Opcodes.ASM9, mv);
        }

        void flush() {
            if (pendingIconst2) {
                pendingIconst2 = false;
                super.visitInsn(Opcodes.ICONST_2);
            }
        }

        boolean isFixableCreate(int opcode, String owner, String name, String descriptor) {
            return opcode == Opcodes.INVOKESTATIC
                    && "javax/microedition/lcdui/Image".equals(owner)
                    && "createImage".equals(name)
                    && "(Ljavax/microedition/lcdui/Image;IIIII)Ljavax/microedition/lcdui/Image;".equals(descriptor);
        }

        boolean isHandSource() {
            return "ag".equals(lastImageField) || "ah".equals(lastImageField);
        }

        @Override
        public void visitFieldInsn(int opcode, String owner, String name, String descriptor) {
            if (opcode == Opcodes.GETSTATIC
                    && "r".equals(owner)
                    && "Ljavax/microedition/lcdui/Image;".equals(descriptor)) {
                lastImageField = name;
            }
            flush();
            super.visitFieldInsn(opcode, owner, name, descriptor);
        }

        @Override
        public void visitInsn(int opcode) {
            if (opcode == Opcodes.ICONST_2 && !pendingIconst2) {
                pendingIconst2 = true;   // retener hasta la siguiente visita
                return;
            }
            flush();
            super.visitInsn(opcode);
        }

        @Override
        public void visitMethodInsn(int opcode, String owner, String name,
                                    String descriptor, boolean isInterface) {
            boolean fix = isFixableCreate(opcode, owner, name, descriptor)
                    && pendingIconst2 && isHandSource();
            if (pendingIconst2) {
                pendingIconst2 = false;
                super.visitInsn(fix ? Opcodes.ICONST_4 : Opcodes.ICONST_2);
                if (fix) {
                    fixedSites++;
                    System.out.println("[fixhands] createImage(...,4) fuente r." + lastImageField);
                }
            }
            super.visitMethodInsn(opcode, owner, name, descriptor, isInterface);
        }

        // ---- el iconst_2 retenido se libera antes de CUALQUIER otra emision ----

        @Override
        public void visitLabel(org.objectweb.asm.Label label) {
            flush();
            super.visitLabel(label);
        }

        @Override
        public void visitVarInsn(int opcode, int var) {
            flush();
            super.visitVarInsn(opcode, var);
        }

        @Override
        public void visitIntInsn(int opcode, int operand) {
            flush();
            super.visitIntInsn(opcode, operand);
        }

        @Override
        public void visitTypeInsn(int opcode, String type) {
            flush();
            super.visitTypeInsn(opcode, type);
        }

        @Override
        public void visitLdcInsn(Object value) {
            flush();
            super.visitLdcInsn(value);
        }

        @Override
        public void visitJumpInsn(int opcode, org.objectweb.asm.Label label) {
            flush();
            super.visitJumpInsn(opcode, label);
        }

        @Override
        public void visitTableSwitchInsn(int min, int max, org.objectweb.asm.Label dflt,
                                         org.objectweb.asm.Label... labels) {
            flush();
            super.visitTableSwitchInsn(min, max, dflt, labels);
        }

        @Override
        public void visitLookupSwitchInsn(org.objectweb.asm.Label dflt,
                                          int[] keys, org.objectweb.asm.Label[] labels) {
            flush();
            super.visitLookupSwitchInsn(dflt, keys, labels);
        }

        @Override
        public void visitInvokeDynamicInsn(String name, String descriptor,
                                           org.objectweb.asm.Handle bsm,
                                           Object... bootstrapMethodArguments) {
            flush();
            super.visitInvokeDynamicInsn(name, descriptor, bsm, bootstrapMethodArguments);
        }

        @Override
        public void visitMultiANewArrayInsn(String descriptor, int numDimensions) {
            flush();
            super.visitMultiANewArrayInsn(descriptor, numDimensions);
        }

        @Override
        public void visitTryCatchBlock(org.objectweb.asm.Label start, org.objectweb.asm.Label end,
                                       org.objectweb.asm.Label handler, String type) {
            flush();
            super.visitTryCatchBlock(start, end, handler, type);
        }

        @Override
        public void visitFrame(int type, int numLocal, Object[] local, int numStack, Object[] stack) {
            flush();
            super.visitFrame(type, numLocal, local, numStack, stack);
        }

        @Override
        public void visitMaxs(int maxStack, int maxLocals) {
            flush();
            super.visitMaxs(maxStack, maxLocals);
        }

        @Override
        public void visitEnd() {
            flush();
            super.visitEnd();
        }
    }
}
