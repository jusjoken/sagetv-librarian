package librarian;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import javax.xml.parsers.DocumentBuilderFactory;
import org.w3c.dom.Document;
import org.w3c.dom.Element;
import org.w3c.dom.NodeList;

/** Tells Emby and/or Plex that a file appeared (or disappeared) at a path. */
final class Notifier {
  private final Config config;

  Notifier(Config config) {
    this.config = config;
  }

  void fileAdded(java.io.File file) {
    notifyEmby(file.getAbsolutePath(), "Created");
    notifyPlex(file.getParentFile().getAbsolutePath());
  }

  void filesRemoved(java.io.File[] files) {
    for (java.io.File f : files) notifyEmby(f.getAbsolutePath(), "Deleted");
    notifyPlex(files[0].getParentFile().getAbsolutePath());
  }

  private void notifyEmby(String sagePath, String updateType) {
    String url = config.embyUrl();
    if (url.isEmpty()) return;
    String path = config.embyPathMap().map(sagePath);
    String body = "{\"Updates\":[{\"Path\":" + json(path) + ",\"UpdateType\":\"" + updateType + "\"}]}";
    try {
      int code = http("POST", trimSlash(url) + "/emby/Library/Media/Updated", config.embyApiKey(), body);
      Log.info("Emby notified (" + updateType + " " + path + ") -> HTTP " + code);
    } catch (Exception e) {
      Log.error("Emby notification failed for " + path, e);
    }
  }

  private void notifyPlex(String sageDir) {
    String url = config.plexUrl();
    if (url.isEmpty()) return;
    String dir = config.plexPathMap().map(sageDir);
    try {
      String section = plexSectionFor(dir);
      if (section == null) {
        Log.warn("Plex: no library section contains " + dir + "; check the Plex path mapping");
        return;
      }
      String refresh = trimSlash(url) + "/library/sections/" + section + "/refresh?path="
          + URLEncoder.encode(dir, "UTF-8") + "&X-Plex-Token=" + URLEncoder.encode(config.plexToken(), "UTF-8");
      int code = http("GET", refresh, null, null);
      Log.info("Plex notified (section " + section + ", " + dir + ") -> HTTP " + code);
    } catch (Exception e) {
      Log.error("Plex notification failed for " + dir, e);
    }
  }

  /** Section key whose location is the longest prefix of dir, or null. */
  private String plexSectionFor(String dir) throws Exception {
    String sections = trimSlash(config.plexUrl()) + "/library/sections?X-Plex-Token="
        + URLEncoder.encode(config.plexToken(), "UTF-8");
    byte[] xml = fetch(sections);
    DocumentBuilderFactory dbf = DocumentBuilderFactory.newInstance();
    dbf.setFeature("http://apache.org/xml/features/disallow-doctype-decl", true);
    Document doc = dbf.newDocumentBuilder().parse(new java.io.ByteArrayInputStream(xml));
    NodeList dirs = doc.getElementsByTagName("Directory");
    String best = null;
    int bestLen = -1;
    for (int i = 0; i < dirs.getLength(); i++) {
      Element d = (Element) dirs.item(i);
      NodeList locs = d.getElementsByTagName("Location");
      for (int j = 0; j < locs.getLength(); j++) {
        String loc = ((Element) locs.item(j)).getAttribute("path");
        if (loc.isEmpty()) continue;
        String norm = loc.endsWith("/") || loc.endsWith("\\") ? loc.substring(0, loc.length() - 1) : loc;
        boolean under = dir.equals(norm) || dir.startsWith(norm + "/") || dir.startsWith(norm + "\\");
        if (under && norm.length() > bestLen) {
          best = d.getAttribute("key");
          bestLen = norm.length();
        }
      }
    }
    return best;
  }

  private static int http(String method, String url, String embyToken, String jsonBody) throws Exception {
    HttpURLConnection c = (HttpURLConnection) new URL(url).openConnection();
    c.setConnectTimeout(10000);
    c.setReadTimeout(20000);
    c.setRequestMethod(method);
    if (embyToken != null && !embyToken.isEmpty()) c.setRequestProperty("X-Emby-Token", embyToken);
    if (jsonBody != null) {
      c.setDoOutput(true);
      c.setRequestProperty("Content-Type", "application/json");
      try (OutputStream os = c.getOutputStream()) {
        os.write(jsonBody.getBytes(StandardCharsets.UTF_8));
      }
    }
    int code = c.getResponseCode();
    try (InputStream in = code >= 400 ? c.getErrorStream() : c.getInputStream()) {
      if (in != null) while (in.read() != -1) { /* drain */ }
    }
    c.disconnect();
    return code;
  }

  private static byte[] fetch(String url) throws Exception {
    HttpURLConnection c = (HttpURLConnection) new URL(url).openConnection();
    c.setConnectTimeout(10000);
    c.setReadTimeout(20000);
    c.setRequestProperty("Accept", "application/xml");
    int code = c.getResponseCode();
    if (code >= 400) throw new java.io.IOException("HTTP " + code + " from " + url.replaceAll("X-Plex-Token=[^&]*", "X-Plex-Token=***"));
    try (InputStream in = c.getInputStream(); ByteArrayOutputStream out = new ByteArrayOutputStream()) {
      byte[] buf = new byte[8192];
      int n;
      while ((n = in.read(buf)) != -1) out.write(buf, 0, n);
      return out.toByteArray();
    } finally {
      c.disconnect();
    }
  }

  private static String trimSlash(String url) {
    return url.endsWith("/") ? url.substring(0, url.length() - 1) : url;
  }

  private static String json(String s) {
    StringBuilder sb = new StringBuilder("\"");
    for (char ch : s.toCharArray()) {
      if (ch == '"' || ch == '\\') sb.append('\\').append(ch);
      else if (ch < 0x20) sb.append(String.format("\\u%04x", (int) ch));
      else sb.append(ch);
    }
    return sb.append('"').toString();
  }
}
