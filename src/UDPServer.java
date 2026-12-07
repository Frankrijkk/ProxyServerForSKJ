import java.io.IOException;
import java.net.DatagramPacket;
import java.net.DatagramSocket;
import java.net.SocketException;
import java.util.concurrent.ExecutorService;

public class UDPServer implements Runnable{
    int port;
    Proxy owner;
    ExecutorService clientPool;
    ExecutorService workerPool;
    DatagramSocket socket;
    private volatile boolean running=true;
    public UDPServer(int port,Proxy owner, ExecutorService clientPool, ExecutorService workerPool) {
        System.out.println("UDP Server created");
        this.owner = owner;
        this.clientPool = clientPool;
        this.workerPool = workerPool;
        this.port = port;
        try {
            socket = new DatagramSocket(port);

        } catch (SocketException e) {
            System.out.println("COULDNT OPEN UDP SERVER ON PORT");
            e.printStackTrace();
            System.exit(3);
    }}

    @Override
    public void run() {
        System.out.println("Starting listening for UDP");
        while(running){
            byte[] buffer = new byte[1024];
            System.out.println("UDP LISTENING");
            DatagramPacket request = new DatagramPacket(buffer,buffer.length);
            try {
                socket.receive(request);
                clientPool.submit(new ClientHandler(socket,workerPool,owner,request));
            } catch (IOException e) {
                if (running) {
                    e.printStackTrace();
                    continue;
                }
                break;
            }
        }
        System.out.println("UDP Listener closed");

    }
    public void stop(){
        running=false;
        socket.close();
    }
}
