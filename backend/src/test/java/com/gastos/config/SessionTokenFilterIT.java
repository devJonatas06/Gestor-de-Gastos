package com.gastos.config;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.options;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.gastos.support.IntegrationTest;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

class SessionTokenFilterIT extends IntegrationTest {

    private static final String APP_ORIGIN = "app://gastos";

    @Autowired
    MockMvc mvc;

    @Test
    void rejectsRequestWithoutToken() throws Exception {
        mvc.perform(get("/api/health"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("UNAUTHORIZED"));
    }

    @Test
    void rejectsWrongToken() throws Exception {
        mvc.perform(get("/api/health").header("X-Session-Token", "errado")).andExpect(status().isUnauthorized());
    }

    @Test
    void acceptsCorrectToken() throws Exception {
        mvc.perform(get("/api/health").header("X-Session-Token", TOKEN))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("UP"));
    }

    @Test
    void unknownApiPathAlsoRequiresToken() throws Exception {
        mvc.perform(get("/api/nao-existe")).andExpect(status().isUnauthorized());
        mvc.perform(get("/api/nao-existe").header("X-Session-Token", TOKEN))
                .andExpect(status().isNotFound())
                .andExpect(content -> MediaType.APPLICATION_PROBLEM_JSON.isCompatibleWith(
                        MediaType.parseMediaType(content.getResponse().getContentType())));
    }

    @Test
    void preflightFromAppNeedsNoToken() throws Exception {
        mvc.perform(options("/api/health").header("Origin", APP_ORIGIN)
                        .header("Access-Control-Request-Method", "GET")
                        .header("Access-Control-Request-Headers", "X-Session-Token"))
                .andExpect(status().isOk())
                .andExpect(header().string("Access-Control-Allow-Origin", APP_ORIGIN));
    }

    @Test
    void unauthorizedResponseIsReadableByTheApp() throws Exception {
        mvc.perform(get("/api/health").header("Origin", APP_ORIGIN))
                .andExpect(status().isUnauthorized())
                .andExpect(header().string("Access-Control-Allow-Origin", APP_ORIGIN));
    }

    @Test
    void otherOriginsAreRejectedEvenWithToken() throws Exception {
        for (String origin : new String[] {"http://evil.example", "null", "http://127.0.0.1:5173"}) {
            mvc.perform(get("/api/health").header("Origin", origin).header("X-Session-Token", TOKEN))
                    .andExpect(status().isForbidden());
        }
    }

    @Test
    void swaggerIsOffOutsideDev() throws Exception {
        mvc.perform(get("/v3/api-docs")).andExpect(status().isNotFound());
        mvc.perform(get("/swagger-ui.html")).andExpect(status().isNotFound());
    }
}
