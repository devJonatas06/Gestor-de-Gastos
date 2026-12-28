package com.gastos.config;

import static org.assertj.core.api.Assertions.assertThat;

import com.gastos.GastosApplication;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.file.Path;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;

/** Sobe o servidor de verdade, como o Electron faz, e fala com ele pela porta anunciada. */
@ExtendWith(OutputCaptureExtension.class)
class DevProfileIT {

    private static final String TOKEN = "token-secreto-da-sessao";

    @TempDir
    Path dataDir;

    @Test
    void announcesPortAndServesDevTools(CapturedOutput output) throws Exception {
        String[] args = {"--app.data-dir=" + dataDir, "--GASTOS_SESSION_TOKEN=" + TOKEN,
            "--spring.profiles.active=dev"};
        try (var context = GastosApplication.start(args); HttpClient client = HttpClient.newHttpClient()) {
            Matcher ready = Pattern.compile("(?m)^GASTOS_READY \\{\"port\":(\\d+)}$").matcher(output.getOut());
            assertThat(ready.find()).isTrue();
            String base = "http://127.0.0.1:" + ready.group(1);

            HttpResponse<String> health = client.send(HttpRequest.newBuilder(URI.create(base + "/api/health"))
                    .header("X-Session-Token", TOKEN).header("Origin", "http://127.0.0.1:5173").build(),
                    HttpResponse.BodyHandlers.ofString());
            HttpResponse<String> docs = client.send(HttpRequest.newBuilder(URI.create(base + "/v3/api-docs")).build(),
                    HttpResponse.BodyHandlers.ofString());

            assertThat(health.statusCode()).isEqualTo(200);
            assertThat(health.headers().firstValue("Access-Control-Allow-Origin")).hasValue("http://127.0.0.1:5173");
            assertThat(docs.statusCode()).isEqualTo(200);
            assertThat(docs.body()).contains("X-Session-Token");
        }
        assertThat(output.getAll()).doesNotContain(TOKEN);
    }
}
