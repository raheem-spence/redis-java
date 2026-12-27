import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.ServerSocket;
import java.net.Socket;
import java.util.concurrent.ConcurrentHashMap;

public class Main {
    private static final ConcurrentHashMap<String, RedisValue> redisMap = new ConcurrentHashMap<>();

    public record RedisValue(String value, long currentTimeMs){};
    /* example in hashmap:
        foo is the key, bar is the string value and 100 is the expiry in ms
        { foo: (bar, 100) }
     */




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

          /*
         Socket - one connection to one client, like one phone call --- ten clients, ten sockets
           - two ends:
               1. server: IP=127.0.0.1 (this device, whichever machine the codes running on), port 6379 (we picked it)
               2. client: IP=127.0.0.1, random port (the OS picked it)
           - same IP because the client and server run on the same machine
           - the ports are what tell the two ends apart
           - each end, has an input and output stream where one side writes the other side reads
           - *my code is the server!*


          InputStream - the bytes the client sends us
          .getInputSteam() - grab the sockets incoming side, the earpiece where the clients bytes come in
          .getOutputStream() - grabs the sockets outgoing side, the mouthpiece for sending bytes back to client
          .read() - waits for bytes arrive then copies them into buffer (bucket) where you can look at them
            - "-1" means the client hung up so no requests are coming, the client closed connection
            - then .read() hands back the count, how many bytes it put into the buffer

          Why bytes? The network only moves numbers, so we turn them into text ourselves so text, videos, everything
          on the computer is bytes in the end (1 byte = 8 bits, 8 little on and off switches)
           */


          InputStream inputStream = socket.getInputStream();
          OutputStream outputStream = socket.getOutputStream();

//        buckets for incoming bytes, 1024 is plenty for short commands (arbitrary amount, 1024 is a common default)
          byte[] buffer = new byte[1024];
          int bytesRead;

          while ((bytesRead = inputStream.read(buffer)) != -1) {

              /*
              Arguments:
              1. buffer - which bytes to turn into text
              2. 0 - where to start, start at index 0
              3. bytesRead - how many bytes to take, just the ones that actually came in

              String() turns the bytes into one string so we can actually read the command

              \r - back to start of the line
              \n - newline
              \r\n - means end of this piece, RESP (Redis serialization(means turning stuff into bytes to send)
              protocol, Redis' own rules for packing messages into bytes so clients and servers understand eachother)
              using this a divider between parts

               */

              String request = new String(buffer, 0, bytesRead);

//              *2\r\n$4\r\nECHO\r\n$3\r\nhey\r\n

              String[] parts = request.split("\r\n");

//            ["*2", "$4", "ECHO", "$3", "hey"]

              if (parts.length > 4 && parts[2].equalsIgnoreCase("ECHO")) {
                  String response = "$%d\r\n%s\r\n".formatted(parts[4].getBytes().length, parts[4]);

                  // .getBytes() - turns a string back into bytes because the mouthpiece, output stream, only takes bytes
                  outputStream.write(response.getBytes());
              } else if (parts.length > 2 && parts[2].equalsIgnoreCase("PING")) {
                  outputStream.write("+PONG\r\n".getBytes());
              } else if (parts.length > 8 && parts[2].equalsIgnoreCase("SET")) {
                  // example: *5\r\n$3\r\nSET\r\n$3\r\nfoo\r\n$3\r\nbar\r\n$2\r\nEX\r\n$2\r\n10\r\n
                  long expiryNumber = parts[8].equalsIgnoreCase("PX") ?
                          Long.parseLong(parts[10]) : Long.parseLong(parts[10]) * 1000;

                  long expiry = expiryNumber + System.currentTimeMillis();

                  redisMap.put(parts[4], new RedisValue(parts[6], expiry));
                  System.out.println(redisMap.get(parts[4]));
                  outputStream.write("+OK\r\n".getBytes());

              } else if (parts.length > 6 && parts[2].equalsIgnoreCase("SET")) {
                  // example: *3\r\n$3\r\nSET\r\n$3\r\nfoo\r\n$3\r\nbar\r\n
                  // no expiry
                  redisMap.put(parts[4], new RedisValue(parts[6], -1));
                  outputStream.write("+OK\r\n".getBytes());

              } else if (parts.length > 4 && parts[2].equalsIgnoreCase("GET")) {
//                  *2\r\n$3\r\nGET\r\n$3\r\nfoo\r\n
                  RedisValue value = redisMap.get(parts[4]);

                  String response = "";

                  if (value.currentTimeMs == -1) {
                      response = "$%d\r\n%s\r\n".formatted(value.value.getBytes().length, value.value);
                  } else if (value.currentTimeMs < System.currentTimeMillis()) {
                      // send back the null bulk string if expired and remove object from hashmap
                      redisMap.remove(parts[4]);
                      response = "$-1\r\n";
                  } else {
                      response = "$%d\r\n%s\r\n".formatted(value.value.getBytes().length, value.value);
                  }

                  outputStream.write(response.getBytes());
              } else {
                  if (parts.length < 3) {
                      outputStream.write(("-ERR unknown command\r\n".getBytes()));
                  } else {
                      outputStream.write(("-ERR unknown command '%s'\r\n".formatted(parts[2]).getBytes()));
                  }
              }
          }
      } catch (IOException e) {
          System.out.println("Client error: " + e.getMessage());
      }
  }
}
