package netmonitor.server;

import java.io.IOException;
import java.net.DatagramPacket;
import java.net.DatagramSocket;
import java.net.SocketException;
import java.nio.charset.StandardCharsets;
import java.util.List;

/** Envía notificaciones UDP a todos los clientes registrados. */
public final class UdpBroadcaster implements AutoCloseable {

    public static final int UDP_SERVER_PORT = 6000;

    private final ClientRegistry registry;
    private final DatagramSocket socket;

    public UdpBroadcaster(ClientRegistry registry) throws SocketException {
        this.registry = registry;
        // El servidor mantiene un único socket UDP abierto en el puerto 6000.
        this.socket = new DatagramSocket(UDP_SERVER_PORT);
    }

}
