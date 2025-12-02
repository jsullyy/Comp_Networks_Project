import java.io.*;
import java.net.*;
import java.util.*;

public class Server {

    private static final int PORT = 5042;
    private static final Map<String, String> userDB = new HashMap<>();
    private static final Map<String, ClientHandler> clients = Collections.synchronizedMap(new HashMap<>());

    public static void main(String[] args) throws IOException {

        userDB.put("user1", "pass1");
        userDB.put("user2", "pass2");

        ServerSocket serverSocket = new ServerSocket(PORT);
        System.out.println("server started on port " + PORT);

        while (true) {
            Socket socket = serverSocket.accept();
            new Thread(new ClientHandler(socket)).start();
        }
    }

    static class ClientHandler implements Runnable {
        private Socket socket;
        private String username;
        private DataInputStream in;
        private DataOutputStream out;

        public ClientHandler(Socket socket) {
            this.socket = socket;
        }

        public void run() {
            try {
                in = new DataInputStream(socket.getInputStream());
                out = new DataOutputStream(socket.getOutputStream());

                sendLine("enter username-");
                String user = readLine();

                sendLine("enter password-");
                String pass = readLine();

                if (!authenticate(user, pass)) {
                    sendLine("auth didnt work");
                    socket.close();
                    return;
                }

                this.username = user;
                clients.put(username, this);
                sendLine("ok you in");
                broadcast("[" + username + "] came online");
                System.out.println(username + " connected");

                while (true) {
                    String line = readLine();
                    if (line == null || line.equalsIgnoreCase("/quit")) break;

                    if (line.startsWith("/msg ")) {
                        handlePrivateMessage(line);
                    } else if (line.startsWith("/file ")) {
                        handleFileTransfer(line);
                    } else {
                        broadcast("[" + username + "]: " + line);
                    }
                }

            } catch (IOException e) {
                System.out.println("lost connect with " + username);
            } finally {
                disconnectUser();
            }
        }

        private boolean authenticate(String user, String pass) {
            return userDB.containsKey(user) && userDB.get(user).equals(pass);
        }

        private void disconnectUser() {
            try {
                if (username != null) {
                    clients.remove(username);
                    broadcast("[" + username + "] left chat");
                    System.out.println(username + " disconnected");
                }
                socket.close();
            } catch (IOException ignore) {}
        }

        private void handlePrivateMessage(String line) throws IOException {
            String[] parts = line.split(" ", 3);
            if (parts.length < 3) {
                sendLine("bad msg format");
                return;
            }

            String toUser = parts[1];
            String msg = "[" + username + " -> you]: " + parts[2];

            ClientHandler receiver = clients.get(toUser);
            if (receiver != null) {
                receiver.sendLine(msg);
            } else {
                sendLine("cant find that user");
            }
        }

        private void handleFileTransfer(String line) throws IOException {
            String[] parts = line.split(" ");
            if (parts.length < 3) return;

            String toUser = parts[1];
            String fileName = parts[2];

            int fileSize = in.readInt();
            byte[] buffer = new byte[fileSize];
            in.readFully(buffer);

            ClientHandler receiver = clients.get(toUser);

            if (receiver != null) {
                receiver.sendLine("/file " + username + " " + fileName);
                receiver.out.writeInt(fileSize);
                receiver.out.write(buffer);
                receiver.out.flush();
                sendLine("the file was sent to " + toUser);
            } else {
                sendLine("cant send file user offline");
            }
        }

        private void broadcast(String message) {
            synchronized (clients) {
                for (ClientHandler client : clients.values()) {
                    try {
                        client.sendLine(message);
                    } catch (IOException ignore) {}
                }
            }
        }

        private void sendLine(String line) throws IOException {
            out.writeUTF(line);
        }

        private String readLine() throws IOException {
            return in.readUTF();
        }
    }
}