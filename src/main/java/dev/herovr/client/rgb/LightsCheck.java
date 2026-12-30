package dev.herovr.client.rgb;

import com.sun.net.httpserver.HttpServer;

import java.io.IOException;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.ServerSocket;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;

/** Only for the tests: stands in for OpenRGB and Razer, and looks at what arrives. */
public final class LightsCheck {
    private LightsCheck() {}

    private static void text(ByteBuffer b, String s) { b.putShort((short) (s.length() + 1)).put(s.getBytes(StandardCharsets.UTF_8)).put((byte) 0); }

    private static byte[] keyboard() {
        ByteBuffer b = ByteBuffer.allocate(4096).order(ByteOrder.LITTLE_ENDIAN);
        b.putInt(0).putInt(5);
        for (String s : new String[]{"Test Board", "about", "1", "2", "here"}) text(b, s);
        b.putShort((short) 1).putInt(0);
        text(b, "Direct");
        for (int i = 0; i < 9; i++) b.putInt(i);
        b.putShort((short) 1).putInt(7);
        b.putShort((short) 1);
        text(b, "Keyboard");
        b.putInt(2).putInt(3).putInt(3).putInt(3).putShort((short) (8 + 16)).putInt(2).putInt(2).putInt(0).putInt(1).putInt(-1).putInt(2);
        b.putShort((short) 3);
        for (String s : new String[]{"Key: Escape", "Key: W", "Logo"}) { text(b, s); b.putInt(0); }
        b.putShort((short) 3).putInt(1).putInt(2).putInt(3);
        b.putInt(0, b.position());
        return java.util.Arrays.copyOf(b.array(), b.position());
    }

    private static void is(boolean ok, String what) throws IOException { if (!ok) throw new IOException(what); }

    public static void run() throws Exception {
        try (ServerSocket server = new ServerSocket(0, 1, InetAddress.getByName("127.0.0.1"))) {
            CompletableFuture<byte[]> lit = new CompletableFuture<>(), after = new CompletableFuture<>();
            Thread t = new Thread(() -> {
                try (var s = server.accept()) {
                    var in = s.getInputStream();
                    while (true) {
                        ByteBuffer head = ByteBuffer.wrap(in.readNBytes(16)).order(ByteOrder.LITTLE_ENDIAN);
                        if (head.remaining() < 16) return;
                        int what = head.getInt(8);
                        byte[] data = in.readNBytes(head.getInt(12)), back = what == 0 ? new byte[]{1, 0, 0, 0} : what == 1 ? keyboard() : null;
                        if (back != null) s.getOutputStream().write(ByteBuffer.allocate(16 + back.length).order(ByteOrder.LITTLE_ENDIAN).put(head.array(), 0, 12).putInt(back.length).put(back).array());
                        if (what == 1050 && !lit.complete(data)) after.complete(data);
                    }
                } catch (IOException e) { lit.completeExceptionally(e); }
            });
            t.setDaemon(true);
            t.start();
            OpenRgb o = new OpenRgb(server.getLocalPort());
            is(o.name().equals("Test Board"), "its name: " + o.name());
            o.show(Picture.only('W', 0x112233));
            byte[] d = lit.get(5, TimeUnit.SECONDS);
            is(d.length == 18 && d[0] == 18 && d[4] == 3 && d[6] == 0 && d[10] == 0x11 && d[11] == 0x22 && d[12] == 0x33, "W: " + java.util.Arrays.toString(d));
            o.close();
            byte[] e = after.get(5, TimeUnit.SECONDS);
            is(e[6] == 1 && e[10] == 2 && e[14] == 3, "what was there before: " + java.util.Arrays.toString(e));
        }
        HttpServer razer = HttpServer.create(new InetSocketAddress(InetAddress.getByName("127.0.0.1"), 0), 0);
        CompletableFuture<String> shown = new CompletableFuture<>(), gone = new CompletableFuture<>();
        String at = "http://127.0.0.1:" + razer.getAddress().getPort();
        razer.createContext("/", x -> {
            String path = x.getRequestURI().getPath(), body = new String(x.getRequestBody().readAllBytes(), StandardCharsets.UTF_8);
            if (path.endsWith("/keyboard")) shown.complete(body);
            if (x.getRequestMethod().equals("DELETE")) gone.complete(path);
            byte[] back = (path.equals("/razer/chromasdk") ? "{\"sessionid\":1,\"uri\":\"" + at + "/sid=1/chromasdk\"}" : "{\"result\":0}").getBytes(StandardCharsets.UTF_8);
            x.sendResponseHeaders(200, back.length);
            x.getResponseBody().write(back);
            x.close();
        });
        razer.start();
        try {
            Chroma c = new Chroma(at + "/razer/chromasdk");
            c.show(Picture.only('W', 0x112233));
            var rows = com.google.gson.JsonParser.parseString(shown.get(5, TimeUnit.SECONDS)).getAsJsonObject().getAsJsonArray("param");
            is(rows.size() == 6 && rows.get(0).getAsJsonArray().size() == 22 && rows.get(2).getAsJsonArray().get(3).getAsInt() == 0x332211, "W: " + rows);
            c.close();
            is(gone.get(5, TimeUnit.SECONDS).equals("/sid=1/chromasdk"), "said goodbye");
        } finally { razer.stop(0); }
    }
}
