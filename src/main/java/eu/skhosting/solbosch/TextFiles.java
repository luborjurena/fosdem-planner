package eu.skhosting.solbosch;

import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.Reader;
import java.nio.charset.StandardCharsets;

final class TextFiles {
    private static final int MAX_CHARS = 12_000_000;

    private TextFiles() {}

    // Limit single-line JSON feeds as well as multi-line files. Calendar parsing
    // expects LF even when the server or bundled file uses CRLF.
    static String read(InputStream stream) throws IOException {
        try (Reader reader = new InputStreamReader(stream, StandardCharsets.UTF_8)) {
            StringBuilder result = new StringBuilder();
            char[] buffer = new char[8192];
            int count;
            while ((count = reader.read(buffer)) != -1) {
                if (result.length() + count > MAX_CHARS) throw new IOException("Response too large");
                result.append(buffer, 0, count);
            }
            return result.toString().replace("\r\n", "\n").replace('\r', '\n');
        }
    }
}
