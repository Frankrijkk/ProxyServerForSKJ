import java.io.IOException;
import java.net.DatagramSocket;
import java.net.ServerSocket;
import java.util.concurrent.*;

public class Server implements Runnable {
    Proxy owner;
    int port;
    ExecutorService clientPool;
    ExecutorService workerPool;

    public Server(int port,Proxy proxy) {
        System.out.println("Created Server. Trying to start the TCP and UDP sockets");
        owner = proxy;
        this.port=port;
        clientPool = Executors.newCachedThreadPool();
        workerPool = Executors.newCachedThreadPool();
    }

    @Override
    public void run() {
            new Thread(new TCPServer(port,clientPool,workerPool,owner)).start();
            new Thread(new UDPServer(port,owner,clientPool,workerPool)).start();


    }
}
