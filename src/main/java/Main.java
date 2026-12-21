import java.io.IOException;
import java.io.InputStream;
import java.net.ServerSocket;
import java.net.Socket;

public class Main {
  public static void main(String[] args){
    // You can use print statements as follows for debugging, they'll be visible when running tests.
    System.out.println("Logs from your program will appear here!");

    //  Uncomment the code below to pass the first stage
        ServerSocket serverSocket = null;
        int port = 6379;
        try {
          serverSocket = new ServerSocket(port);
          // Since the tester restarts your program quite often, setting SO_REUSEADDR
          // ensures that we don't run into 'Address already in use' errors
          serverSocket.setReuseAddress(true);

          while (true) {
              Socket clientSocket = serverSocket.accept();
              new Thread(() -> handleClient(clientSocket)).start();
          }


        } catch (IOException e) {
          System.out.println("IOException: " + e.getMessage());
        } finally {
          try {
            if (serverSocket != null) {
              serverSocket.close();
            }
          } catch (IOException e) {
            System.out.println("IOException: " + e.getMessage());
          }
        }
  }

  private static void handleClient(Socket socket) {
      try (socket) {

          InputStream inputStream = socket.getInputStream();
          byte[] buffer = new byte[1024];
          int bytesRead;

          while ((bytesRead = inputStream.read(buffer)) != -1) {
              String request = new String(buffer, 0, bytesRead);

//              *2\r\n$4\r\nECHO\r\n$3\r\nhey\r\n

              String[] parts = request.split("\r\n");

//            ["*2", "$4", "ECHO", "$3", "hey"]

              if (parts[2].equalsIgnoreCase("ECHO")) {
                  String response = "$%d\r\n%s\r\n".formatted(parts[4].length(), parts[4]);

                  socket.getOutputStream().write(response.getBytes());
              } else {
                  socket.getOutputStream().write("+PONG\r\n".getBytes());
              }
          }
      } catch (IOException e) {
          System.out.println("Client error: " + e.getMessage());
      }
  }


}
