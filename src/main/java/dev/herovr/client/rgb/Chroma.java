package dev.herovr.client.rgb;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import java.io.IOException;
import java.net.HttpURLConnection;
import java.net.URI;
import java.nio.charset.StandardCharsets;

/** Razer keyboards (and what else Razer Synapse drives), through its own local web address. */
final class Chroma implements Lights.Device {
    private final String at;
    private long beat;

    Chroma(String start) throws IOException {
        JsonObject o = new JsonObject(), who = new JsonObject();
        who.addProperty("name", "HeroVR");
        who.addProperty("contact", "HeroVR");
        JsonArray what = new JsonArray();
        what.add("keyboard");
        o.addProperty("title", "HeroVR");
        o.addProperty("description", "Your keyboard glows with your powers");
        o.add("author", who);
        o.add("device_supported", what);
        o.addProperty("category", "application");
        JsonObject got = JsonParser.parseString(call(start, "POST", o.toString())).getAsJsonObject();
        if (!got.has("uri")) throw new IOException("Razer says " + got);
        at = got.get("uri").getAsString();
        String host = URI.create(at).getHost();
        if (!"localhost".equals(host) && !"127.0.0.1".equals(host)) throw new IOException("not on this computer: " + at);
    }

    private static String call(String to, String how, String body) throws IOException {
        HttpURLConnection c = (HttpURLConnection) URI.create(to).toURL().openConnection(java.net.Proxy.NO_PROXY);
        c.setConnectTimeout(400);
        c.setReadTimeout(3000);
        c.setRequestMethod(how);
        if (body != null) {
            c.setDoOutput(true);
            c.setRequestProperty("Content-Type", "application/json");
            c.getOutputStream().write(body.getBytes(StandardCharsets.UTF_8));
        }
        if (c.getResponseCode() >= 400) throw new IOException("Razer says " + c.getResponseCode());
        try (var in = c.getInputStream()) { return new String(in.readAllBytes(), StandardCharsets.UTF_8); }
    }

    @Override public String name() { return "Razer Chroma"; }

    @Override
    public void show(Lights.Picture p) throws IOException {
        StringBuilder s = new StringBuilder("{\"effect\":\"CHROMA_CUSTOM\",\"param\":[");
        for (int y = 0; y < Board.ROWS; y++) {
            s.append(y == 0 ? "[" : ",[");
            for (int x = 0; x < Board.COLUMNS; x++) { int c = p.spot(y, x); s.append(x == 0 ? "" : ",").append((c & 255) << 16 | c & 0xFF00 | c >> 16 & 255); } // blue first
            s.append(']');
        }
        call(at + "/keyboard", "PUT", s.append("]}").toString());
        long t = System.nanoTime();
        if (t - beat > 1_000_000_000L) { beat = t; call(at + "/heartbeat", "PUT", ""); }
    }

    /** Razer brings back what was there. */
    @Override public void close() { try { call(at, "DELETE", null); } catch (IOException ignored) {} }
}
