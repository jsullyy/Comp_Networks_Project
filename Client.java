import java.io.*;
import java.net.*;

public class Client {

    private static final String SERVER = "127.0.0.1";
    private static final int PORT = 5042;

    public static void main(String[] args) throws IOException {

        Socket socket = new Socket(SERVER, PORT);
        DataInputStream in = new DataInputStream(socket.getInputStream());
        DataOutputStream out = new DataOutputStream(socket.getOutputStream());
        BufferedReader console = new BufferedReader(new InputStreamReader(System.in));

        System.out.println(in.readUTF());
        out.writeUTF(console.readLine());

        System.out.println(in.readUTF());
        out.writeUTF(console.readLine());

        String loginResponse = in.readUTF();
        if (!loginResponse.equals("ok you in")) {
            System.out.println(loginResponse);
            socket.close();
            return;
        }

        System.out.println("you connected. type /quit to leave.");

        new Thread(() -> {
            try {
                while (true) {
                    String line = in.readUTF();
                    if (line.startsWith("/file ")) {
                        handleFileReceive(line, in);
                    } else {
                        System.out.println(line);
                    }
                }
            } catch (IOException e) {
                System.out.println("server gone or you got kicked");
            }
        }).start();

        String input;
        while ((input = console.readLine()) != null) {

            if (input.equalsIgnoreCase("/quit")) {
                out.writeUTF("/quit");
                socket.close();
                System.out.println("you left the chat");
                break;
            }

            if (input.startsWith("/sendfile ")) {
                String[] parts = input.split(" ", 3);
                if (parts.length == 3) {
                    sendFile(parts[1], parts[2], out);
                } else {
                    System.out.println("wrong file command format");
                }
            } else {
                out.writeUTF(input);
            }
        }
    }

    private static void handleFileReceive(String header, DataInputStream in) throws IOException {
        String[] parts = header.split(" ", 3);
        String sender = parts[1];
        String fileName = parts[2];

        int fileSize = in.readInt();
        byte[] buffer = new byte[fileSize];
        in.readFully(buffer);

        FileOutputStream fos = new FileOutputStream("received_" + fileName);
        fos.write(buffer);
        fos.close();

        System.out.println("you got file '" + fileName + "' from " + sender);
    }

    private static void sendFile(String recipient, String filePath, DataOutputStream out) {
        try {
            File file = new File(filePath);

            if (!file.exists()) {
                System.out.println("file doesnt exist");
                return;
            }

            FileInputStream fis = new FileInputStream(file);
            byte[] data = new byte[(int) file.length()];
            fis.read(data);
            fis.close();

            out.writeUTF("/file " + recipient + " " + file.getName());
            out.writeInt(data.length);
            out.write(data);
            out.flush();

            System.out.println("the file was sent");
        } catch (IOException e) {
            System.out.println("file didnt send cause " + e.getMessage());
        }
    }
}