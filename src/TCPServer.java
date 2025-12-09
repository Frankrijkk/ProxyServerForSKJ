import java.io.*;
import java.net.ServerSocket;
import java.net.Socket;
import java.util.concurrent.ArrayBlockingQueue;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutorService;
import java.util.regex.Pattern;

public class TCPServer implements Runnable {
    int port;
    private ServerSocket serverSocket;
    Proxy owner;
    ExecutorService clientPool;
    ExecutorService workerPool;
    public TCPServer(int port, ExecutorService clientPool,ExecutorService workPool,Proxy proxy){
        System.out.println("created TCP server");
            this.clientPool = clientPool;
            this.workerPool = workPool;
            owner = proxy;
            this.port=port;


    }
    @Override
    public void run() {
        System.out.println("Starting listening for TCP");
        try {
            serverSocket = new ServerSocket(port);
        }catch (IOException e){
            e.printStackTrace();
            System.err.println("COULDNT OPEN TCP SERVER ON PORT "+ port);
            System.exit(3);
        }
        while (true) {
            try {
                System.out.println("TCP LISTENING...");
                Socket client =  serverSocket.accept();
                clientPool.submit(new ClientHandler(client,workerPool,owner));
            } catch (IOException e) {
                e.printStackTrace();
            }
            }
        }
    }

