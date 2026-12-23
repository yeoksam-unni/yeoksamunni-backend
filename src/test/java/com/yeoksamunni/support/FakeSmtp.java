package com.yeoksamunni.support;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.net.InetAddress;
import java.net.ServerSocket;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;

// 가짜 메일 서버. 로그인한 계정마다 다르게 답하고 받은 메일을 모아 둠
public class FakeSmtp implements AutoCloseable {

    public enum Mode {
        OK,
        AUTH_FAIL,      // 앱 비밀번호가 틀림
        LIMIT,          // Gmail 하루 한도 초과
        DROP,           // 로그인하다가 연결이 끊김
        DROP_SENDING,   // 메일을 받다가 연결이 끊김
        BAD_ADDRESS     // 받는 주소가 없음
    }

    public record Mail(String account, String to, String raw) {
    }

    public final List<Mail> mails = new CopyOnWriteArrayList<>();
    public final List<String> logins = new CopyOnWriteArrayList<>();    // 로그인을 시도한 계정
    private final Map<String, Mode> modes = new ConcurrentHashMap<>();
    private final ServerSocket server;
    private volatile int delayMillis;

    public FakeSmtp() {
        try {
            server = new ServerSocket(0, 50, InetAddress.getLoopbackAddress());
        } catch (IOException e) {
            throw new IllegalStateException(e);
        }
        Thread.startVirtualThread(() -> {
            while (!server.isClosed()) {
                try {
                    Socket socket = server.accept();
                    Thread.startVirtualThread(() -> talk(socket));
                } catch (IOException e) {
                    return;
                }
            }
        });
    }

    public int port() {
        return server.getLocalPort();
    }

    public void mode(String account, Mode mode) {
        modes.put(account, mode);
    }

    public void delay(int millis) {
        delayMillis = millis;
    }

    public void reset() {
        mails.clear();
        logins.clear();
        modes.clear();
        delayMillis = 0;
    }

    private void talk(Socket socket) {
        try (socket) {
            BufferedReader in = new BufferedReader(new InputStreamReader(socket.getInputStream(), StandardCharsets.UTF_8));
            OutputStream out = socket.getOutputStream();
            String account = "";
            String to = "";
            say(out, "220 fake");
            for (String line; (line = in.readLine()) != null; ) {
                Mode mode = modes.getOrDefault(account, Mode.OK);
                String command = line.toUpperCase();
                if (command.startsWith("EHLO")) {
                    say(out, "250-fake\r\n250 AUTH PLAIN");
                } else if (command.startsWith("AUTH PLAIN")) {
                    String[] login = new String(Base64.getDecoder().decode(line.substring(11)), StandardCharsets.UTF_8).split("\0");
                    account = login[1];
                    logins.add(account);
                    mode = modes.getOrDefault(account, Mode.OK);
                    if (mode == Mode.DROP) return;
                    say(out, mode == Mode.AUTH_FAIL ? "535 5.7.8 Username and Password not accepted" : "235 ok");
                } else if (command.startsWith("RCPT")) {
                    to = line.substring(line.indexOf('<') + 1, line.indexOf('>'));
                    say(out, mode == Mode.BAD_ADDRESS ? "550 5.1.1 The email account that you tried to reach does not exist" : "250 ok");
                } else if (command.equals("DATA")) {
                    if (mode == Mode.LIMIT) {
                        say(out, "550 5.4.5 Daily user sending limit exceeded");
                        continue;
                    }
                    say(out, "354 go");
                    if (mode == Mode.DROP_SENDING) return;
                    StringBuilder raw = new StringBuilder();
                    for (String body; !(body = in.readLine()).equals("."); ) raw.append(body).append('\n');
                    Thread.sleep(delayMillis);
                    mails.add(new Mail(account, to, raw.toString()));
                    say(out, "250 ok");
                } else if (command.equals("QUIT")) {
                    say(out, "221 bye");
                    return;
                } else {
                    say(out, "250 ok");
                }
            }
        } catch (IOException | InterruptedException e) {
            // 보내는 쪽이 끊음
        }
    }

    private static void say(OutputStream out, String text) throws IOException {
        out.write((text + "\r\n").getBytes(StandardCharsets.UTF_8));
        out.flush();
    }

    @Override
    public void close() {
        try {
            server.close();
        } catch (IOException e) {
            throw new IllegalStateException(e);
        }
    }
}
