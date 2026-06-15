import java.io.*;
import java.lang.management.ManagementFactory;
import java.lang.management.MemoryMXBean;
import java.lang.management.MemoryUsage;
import java.net.ServerSocket;
import java.net.Socket;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.time.format.DateTimeFormatter;

public class ConcurrentServer {
    private static boolean run = true; //track while loop

    public static void main(String[] args) {
        int portNum = 0;
        if (args.length == 1) { //checks if port number was put in command line
            try {
                portNum = Integer.parseInt(args[0]); //turns it into integer if it was in command line
            } catch (NumberFormatException e) {
                System.err.println("Port must be an integer.");
                System.exit(1);
            }
        } else {
            // Prompt user to enter port number if not provided as argument
            BufferedReader reader = new BufferedReader(new InputStreamReader(System.in));
            try {
                System.out.println("Enter server port number (type '0' to cancel):");
                portNum = Integer.parseInt(reader.readLine());
                if(portNum == 0){
                    System.out.println("Shutting down server...");
                    System.exit(0);
                }
            } catch (IOException | NumberFormatException e) {
                System.err.println("Error reading port number. Exiting...");
                System.exit(1);
            }
        }

        try (ServerSocket serverSocket = new ServerSocket(portNum); //connects the server to the port number
             BufferedReader exitReader = new BufferedReader(new InputStreamReader(System.in))) {

            System.out.println("Server has started. Listening on port " + portNum);
            System.out.println("Enter '0' in the server console to shut down the server.");

            serverSocket.setSoTimeout(500); // Set a small timeout for accept()
            while (run) { //when run is true loop through to start handling client requests
                try {
                    // Check for console input
                    if (exitReader.ready()) {
                        String input = exitReader.readLine();
                        if ("0".equals(input.trim())) {
                            System.out.println("Shutting down server...");
                            run = false;
                            break;
                        }
                    }

                    // Try to accept a client connection
                    Socket socket = serverSocket.accept();
                    System.out.println("Client connected");
                    new Thread(new Concurrency(socket)).start();
                } catch (IOException e) {
                    if (e instanceof java.net.SocketTimeoutException) { //if error is socket timeout exception then continue
                        continue;
                    }
                    if (run) {
                        System.err.println("Error handling client connection: " + e.getMessage());
                    }
                }
            }
        } catch (IOException e) {
            System.err.println("Server error: " + e.getMessage());
        }
    }

    private static class Concurrency implements Runnable{

        private final Socket socket;

        public Concurrency(Socket socket){
            this.socket = socket;
        }

        public void run(){
            try (BufferedReader br = new BufferedReader(new InputStreamReader(socket.getInputStream())); //reading the input from client
                 PrintWriter wr = new PrintWriter(socket.getOutputStream(), true)) { //writing output back to the client

                String request;
                while((request = br.readLine()) != null) { //reading through the input from client
                    switch (request) {
                        case "1": //DATE
                            LocalDateTime now = LocalDateTime.now();
                            ZonedDateTime estTime = now.atZone(ZoneId.of("America/New_York"));
                            DateTimeFormatter formatter = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss z");
                            String formattedDateTime = estTime.format(formatter);
                            wr.println(formattedDateTime); //sends formatted date to client
                            wr.flush(); //flushes the writer so it can send other info
                            break;

                        case "2": //UPTIME
                            long upTime = ManagementFactory.getRuntimeMXBean().getUptime() / 1000;
                            wr.println("Uptime: " + upTime + " seconds");
                            wr.flush();
                            break;

                        case "3": //MEMORY USE
                            MemoryMXBean memMX = ManagementFactory.getMemoryMXBean();
                            MemoryUsage heapMemUsage = memMX.getHeapMemoryUsage();
                            long usedMemory = heapMemUsage.getUsed();
                            long maxMem = heapMemUsage.getMax();
                            wr.println("Memory Usage: " + usedMemory + " / " + maxMem + " (used/max)");
                            wr.flush();
                            break;

                        case "4": //NETSTAT
                            wr.println(getCommandOutput(new String[]{"netstat", "-a"})); //uses method getCommandOutput to run linux commands
                            wr.flush();
                            break;

                        case "5": //CURRENT USERS
                            wr.println(getCommandOutput(new String[]{"who"})); //use "whoami" for windows
                            wr.flush();
                            break;

                        case "6": //RUNNING PROCESSES
                            wr.println(getCommandOutput(new String[]{"ps", "-e"})); //this command is for linux/os only
                            wr.flush();
                            break;

                        default:
                            wr.println("Invalid request, please try again"); //if it isn't any of the above numbers it asks to try again
                            wr.flush();
                            break;
                    }
                    break;
                }
            } catch (IOException e) {
                System.err.println("Client request error: " + e.getMessage());
            } finally {
                try {
                    socket.close(); // Close the socket after handling the request
                } catch (IOException e) {
                    System.err.println("Error closing socket: " + e.getMessage());
                }
            }
        }

        }

    private static String getCommandOutput(String[] command) {
        StringBuilder output = new StringBuilder();
        try {
            ProcessBuilder pB = new ProcessBuilder(command); //interacts with command terminal
            Process process = pB.start(); //start the process builder and runs the command
            try (BufferedReader reader = new BufferedReader(new InputStreamReader(process.getInputStream()))) { //getting input stream from process builder
                String line;
                while ((line = reader.readLine()) != null) {
                    output.append(line).append("\n");
                }
            }
            process.waitFor(); //makes sure that even if command terminal freezes it will wait for process to be done before moving on
        } catch (IOException | InterruptedException e) {
            output.append("Error executing command: ").append(e.getMessage());
        }
        return output.toString();
    }

}//server class