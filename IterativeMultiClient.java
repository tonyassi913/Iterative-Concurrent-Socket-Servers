import java.io.*;
import java.net.Socket;
import java.net.UnknownHostException;
import java.util.ArrayList;
import java.util.List;
import java.util.Scanner;
import java.time.Duration;


public class IterativeMultiClient extends Thread{

    private Socket sock;
    private String operation;
    private BufferedReader input;
    private PrintWriter output;
    private long startTime;
    private long endTime;
    private static List<Long> turnAroundTime = new ArrayList<>();

    public MultiClient(Socket sock, String operation) throws IOException {
        this.sock = sock;
        this.operation = operation;

    }

    @Override
    public void run() {
        try {
            output = new PrintWriter(sock.getOutputStream(), true);
            input = new BufferedReader(new InputStreamReader(sock.getInputStream()));
            startTime = System.currentTimeMillis();

            output.println(operation);
            StringBuilder response = new StringBuilder();
            String line;
            try {
                while ((line = input.readLine()) != null) {
                    response.append(line).append("\n");
                    if (input.ready()) {
                        continue;
                    }
                    break;
                }

                endTime = System.currentTimeMillis();
                long calc = endTime - startTime;
                synchronized (turnAroundTime)
                {
                    turnAroundTime.add(calc);
                }

                System.out.println("Server response:\n" + response.toString() + "Turn Around Time: "+ calc + "ms");
                //System.out.println(calc + "ms");
            } catch (IOException e) {
                // Timeout occurred, which is fine if we've read some data
                if (response.length() == 0) {
                    try {
                        throw e; // Re-throw if we haven't read anything
                    } catch (IOException ex) {
                        throw new RuntimeException(ex);
                    }
                }
            }
        } catch (IOException e) {
            throw new RuntimeException(e);
        } finally {
            try {
                if (sock != null && !sock.isClosed()) {
                    output.close();
                    input.close();
                    sock.close();
                }
            } catch (IOException e) {
                System.err.println("Error closing socket: " + e.getMessage());
            }

        }
    }

    public static void main(String[] args) {
        Scanner scanner = new Scanner(System.in);
        long total = 0;

        System.out.println("What network address are you connecting to?");
        String netAddress = scanner.nextLine();
        System.out.println("What port are you connecting to?");
        int port = Integer.parseInt(scanner.nextLine());

        System.out.println("Select an operation (1-7): ");
        String operation = scanner.nextLine();

        System.out.println("How many requests would you like you like to generate (1,5,10,15,20 or 25)");
        int requests = Integer.parseInt(scanner.nextLine());

        MultiClient[] clients = new MultiClient[requests];


        for(int i = 0; i < requests; i++)
        {
            try{
                Socket sock = new Socket(netAddress,port);
                clients[i] = new MultiClient(sock, operation);
                clients[i].start();
            } catch (UnknownHostException e) {
                System.err.println(e.getMessage());
            } catch (IOException e) {
                System.err.println(e.getMessage());
            }

        }

        for(int i = 0; i < requests; i++)
        {
            try{
                clients[i].join();
            } catch (InterruptedException e) {
                System.err.println(e.getMessage());
            }
        }

        synchronized (turnAroundTime) {
            for (long duration : turnAroundTime) {
                total += duration;
                //System.out.println(duration);
            }
        }


        double average = (double) total / requests;
        System.out.println("\nTotal Turn around time: " + total + "ms");
        System.out.println("Average Turn Around Time: " + average + "ms");
        scanner.close();

    }
}