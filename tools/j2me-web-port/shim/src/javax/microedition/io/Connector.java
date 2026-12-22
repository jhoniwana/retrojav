package javax.microedition.io;

/**
 * En este port el juego no tiene red (ni SMS ni HTTP): Connector.open falla
 * con ConnectionNotFoundException, que el juego captura y trata como
 * "operación no disponible", igual que un teléfono sin cobertura.
 */
public final class Connector {

    private Connector() {}

    public static final int READ = 1;
    public static final int WRITE = 2;
    public static final int READ_WRITE = 3;

    public static Connection open(String name) throws ConnectionNotFoundException {
        throw new ConnectionNotFoundException("sin red en el port: " + name);
    }

    public static Connection open(String name, int mode) throws ConnectionNotFoundException {
        throw new ConnectionNotFoundException("sin red en el port: " + name);
    }

    public static Connection open(String name, int mode, boolean timeouts)
            throws ConnectionNotFoundException {
        throw new ConnectionNotFoundException("sin red en el port: " + name);
    }
}
