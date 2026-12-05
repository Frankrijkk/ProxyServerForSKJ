import java.util.concurrent.*;

public class Server implements Runnable {
    Proxy owner;
    int port;
    ExecutorService clientPool;
    ExecutorService workerPool;
    TCPServer tcp;
    UDPServer udp;

    public Server(int port,Proxy proxy) {
        System.out.println("Created Server. Trying to start the TCP and UDP sockets");
        owner = proxy;
        this.port=port;
        clientPool = Executors.newCachedThreadPool();
        workerPool = Executors.newCachedThreadPool();
    }

    @Override
    public void run() {
            tcp = new TCPServer(port,clientPool,workerPool,owner);
            udp = new UDPServer(port,owner,clientPool,workerPool);
            new Thread(tcp).start();
            new Thread(udp).start();
    }
    public void quit(){
        stopListening();
        clientPool.shutdown();
        workerPool.shutdown();

        System.out.println("shut down the executors and servers");
    }
    public void stopListening(){
        tcp.stop();
        udp.stop();
    }

}
