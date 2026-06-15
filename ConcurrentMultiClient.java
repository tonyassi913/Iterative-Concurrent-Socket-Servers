import java.io.*;
import java.net.Socket;
import java.net.UnknownHostException;
import java.util.ArrayList;
import java.util.List;
import java.util.Scanner;



public class ConcurrentMultiClient extends Thread{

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
        long total;

        System.out.println("What network address are you connecting to?");
        String netAddress = scanner.nextLine();
        System.out.println("What port are you connecting to?");
        int port = Integer.parseInt(scanner.nextLine());

        while(true) {

            System.out.println("MENU:\n" +
                    "1. DATE AND TIME\n" +
                    "2. UPTIME\n" +
                    "3. MEMORY USE\n" +
                    "4. NETSTAT\n" +
                    "5. CURRENT USERS\n" +
                    "6. RUNNING PROCESSES\n" +
                    "7. EXIT\n" +
                    "Select an operation (1-7): ");
            String operation = scanner.nextLine();

            if(operation.equals("7")){
                System.out.println("All Done!");
                break;
            }

            System.out.println("How many requests would you like you like to run (1,5,10,15,20,25 or 100)");
            int requests = Integer.parseInt(scanner.nextLine());
            if (requests != 1 && requests != 5 && requests != 10 && requests != 15 && requests != 20 && requests != 25 && requests != 100) {
                System.out.println("Invalid Request");
                return;
            }

            MultiClient[] clients = new MultiClient[requests];
            total = 0;


            for (int i = 0; i < requests; i++) {
                try {
                    Socket sock = new Socket(netAddress, port);
                    clients[i] = new MultiClient(sock, operation);
                    clients[i].start();
                } catch (UnknownHostException e) {
                    System.err.println(e.getMessage());
                } catch (IOException e) {
                    System.err.println(e.getMessage());
                }
            }

            for (int i = 0; i < requests; i++) {
                try {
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
        }
        scanner.close();


    }
}