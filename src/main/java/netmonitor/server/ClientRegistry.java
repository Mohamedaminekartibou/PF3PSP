package netmonitor.server;

import java.util.ArrayList;
import java.util.List;

//  protege el registro compartido de clientes

public final class ClientRegistry {

    private final List<ClientInfo> clients = new ArrayList<>();

    public synchronized void registrarClient(ClientInfo info) {
        if (info == null) {
            throw new IllegalArgumentException("El cliente no puede ser null");
        }
        if (!clients.contains(info)) {
            clients.add(info);
        }
    }

    public synchronized void eliminarClient(ClientInfo info) {
        if (info != null) {
            clients.remove(info);
        }
    }

    public synchronized int getTotalClients() {
        // Se calcula a partir de la lista para evitar que un contador se desajuste.
        return clients.size();
    }

    public synchronized List<ClientInfo> obtenirCopiaClients() {
        // Copia defensiva: el emisor UDP podrá recorrerla sin bloquear el monitor.
        return new ArrayList<>(clients);
    }
}
