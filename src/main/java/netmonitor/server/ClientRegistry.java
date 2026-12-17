package netmonitor.server;

import java.util.ArrayList;
import java.util.List;


public class ClientRegistry {
    private final List<ClientInfo> clients = new ArrayList<>();

    public synchronized void registrarClient(ClientInfo info) {
        if (info == null) {
            throw new IllegalArgumentException("El cliente no puede ser null");
        }
        if (!clients.contains(info)) {
            clients.add(info);
        }
    }
}
