package org.example;

import java.io.BufferedInputStream;
import java.io.BufferedOutputStream;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.net.ServerSocket;
import java.net.Socket;

public class Main {
    private static final int BUFFER_SIZE = 64 * 1024;

    public static void main(String[] args) {
        if (args.length < 1) {
            printUsage();
            return;
        }

        String mode = args[0];

        try {
            if (mode.equalsIgnoreCase("receive")) {
                if (args.length != 2) {
                    printUsage();
                    return;
                }
                int port = Integer.parseInt(args[1]);
                startServer(port);

            } else if (mode.equalsIgnoreCase("send")) {
                if (args.length != 4) {
                    printUsage();
                    return;
                }
                String host = args[1];
                int port = Integer.parseInt(args[2]);
                String filePath = args[3];
                sendFile(host, port, filePath);

            } else {
                printUsage();
            }
        } catch (Exception e) {
            System.err.println("Error: " + e.getMessage());
        }
    }

    private static void printUsage() {
        System.out.println("ZipTransfer CLI");
        System.out.println("Receive: java -jar ZipTransfer.jar receive <port>");
        System.out.println("Send:    java -jar ZipTransfer.jar send <host> <port> <zip-file>");
    }

    // SERVER

    private static void startServer(int port) throws IOException {
        ServerSocket serverSocket = new ServerSocket(port);
        System.out.println("Waiting for connection on port " + port + "...");

        while (true) {
            Socket socket = serverSocket.accept();
            System.out.println("Connected from " + socket.getInetAddress());
            new Thread(() -> handleClient(socket)).start();
        }
    }

    private static void handleClient(Socket socket) {
        try (DataInputStream in = new DataInputStream(
                new BufferedInputStream(socket.getInputStream()))) {

            String fileName = in.readUTF();
            long fileSize = in.readLong();

            File outputFile = new File(fileName);
            System.out.println("Receiving: " + fileName + " (" + fileSize + " bytes)");

            try (FileOutputStream fos = new FileOutputStream(outputFile);
                 BufferedOutputStream bos = new BufferedOutputStream(fos)) {

                byte[] buffer = new byte[BUFFER_SIZE];
                long totalRead = 0;

                while (totalRead < fileSize) {
                    int bytesRead = in.read(buffer, 0,
                            (int) Math.min(buffer.length, fileSize - totalRead));
                    if (bytesRead == -1) break;

                    bos.write(buffer, 0, bytesRead);
                    totalRead += bytesRead;

                    int progress = (int) ((totalRead * 100) / fileSize);
                    System.out.print("\rProgress: " + progress + "%");
                }

                bos.flush();
            }

            System.out.println("\nTransfer complete.");
            socket.close();

        } catch (IOException e) {
            System.err.println("Client error: " + e.getMessage());
        }
    }

    // CLIENT

    private static void sendFile(String host, int port, String filePath) throws IOException {
        File file = new File(filePath);

        if (!file.exists() || !file.getName().endsWith(".zip")) {
            System.err.println("File must exist and be a .zip file");
            return;
        }

        Socket socket = new Socket(host, port);
        System.out.println("Connected to " + host);

        try (DataOutputStream out = new DataOutputStream(
                new BufferedOutputStream(socket.getOutputStream()));
             FileInputStream fis = new FileInputStream(file);
             BufferedInputStream bis = new BufferedInputStream(fis)) {

            out.writeUTF(file.getName());
            out.writeLong(file.length());

            byte[] buffer = new byte[BUFFER_SIZE];
            long totalSent = 0;

            int bytesRead;
            while ((bytesRead = bis.read(buffer)) != -1) {
                out.write(buffer, 0, bytesRead);
                totalSent += bytesRead;

                int progress = (int) ((totalSent * 100) / file.length());
                System.out.print("\rProgress: " + progress + "%");
            }

            out.flush();
        }

        System.out.println("\nTransfer complete.");
        socket.close();
    }
}