package netmonitor.client;

import java.io.IOException;
import java.net.DatagramPacket;
import java.net.DatagramSocket;
import java.net.SocketException;
import java.nio.charset.StandardCharsets;

/* Escucha notificaciones UDP sin bloquear el menú TCP del usuario. */
public final class UdpNotificationListener implements Runnable {

    private final DatagramSocket socketUdp;

    public UdpNotificationListener(DatagramSocket socketUdp) {
        this.socketUdp = socketUdp;
    }

    @Override
    public void run() {
        byte[] buffer = new byte[8_192];

        while (!socketUdp.isClosed()) {
            DatagramPacket packet = new DatagramPacket(buffer, buffer.length);
            try {
                socketUdp.receive(packet);
                String message = new String(
                        packet.getData(),
                        0,
                        packet.getLength(),
                        StandardCharsets.UTF_8
                );
                System.out.println("\n[ALERTA UDP] " + message);
                System.out.print("> ");
            } catch (SocketException exception) {
                // Cerrar el DatagramSocket desbloquea receive() y permite salir del hilo.
                if (!socketUdp.isClosed()) {
                    System.err.println("Error en el listener UDP: " + exception.getMessage());
                }
                break;
            } catch (IOException exception) {
                if (!socketUdp.isClosed()) {
                    System.err.println("No se pudo recibir la notificación UDP: "
                            + exception.getMessage());
                }
            }
        }
    }
}
