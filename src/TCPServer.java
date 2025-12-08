import java.io.*;
import java.net.ServerSocket;
import java.net.Socket;
import java.util.concurrent.ArrayBlockingQueue;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutorService;
import java.util.regex.Pattern;

public class TCPServer implements Runnable {
    private ServerSocket serverSocket;
    Proxy owner;
    ExecutorService clientPool;
    ExecutorService workerPool;
    public TCPServer(int port, ExecutorService clientPool,ExecutorService workPool,Proxy proxy){
        try {
            this.clientPool = clientPool;
            this.workerPool = workPool;
            owner = proxy;
            serverSocket = new ServerSocket(port);
        }catch (IOException e){
            e.printStackTrace();
        }
    }
    @Override
    public void run() {
        while (true) {
            try {
                Socket client =  serverSocket.accept();
                clientPool.submit(new TCPClientHandler(client,workerPool,owner));
            } catch (IOException e) {
                e.printStackTrace();
            }
            }
        }
    }

