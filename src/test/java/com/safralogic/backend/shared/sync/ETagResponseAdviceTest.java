package com.safralogic.backend.shared.sync;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.LocalDateTime;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RestController;

/** O ETag sai nas respostas GET e PUT cujo corpo é Versioned, e só nelas. */
class ETagResponseAdviceTest {

    record Thing(String name, LocalDateTime createdAt, LocalDateTime updatedAt) implements Versioned {
    }

    record Plain(String name) {
    }

    @RestController
    static class Stub {
        private static final LocalDateTime CREATED = LocalDateTime.of(2026, 11, 5, 10, 0);

        @GetMapping("/thing")
        Thing get() {
            return new Thing("a", CREATED, null);
        }

        @PutMapping("/thing")
        Thing put() {
            return new Thing("a", CREATED, CREATED.plusMinutes(1));
        }

        @PostMapping("/thing")
        Thing post() {
            return new Thing("a", CREATED, null);
        }

        @GetMapping("/plain")
        Plain plain() {
            return new Plain("a");
        }

        @GetMapping("/unversioned")
        Thing unversioned() {
            return new Thing("a", null, null);
        }
    }

    private MockMvc mvc;

    @BeforeEach
    void setUp() {
        mvc = MockMvcBuilders.standaloneSetup(new Stub()).setControllerAdvice(new ETagResponseAdvice()).build();
    }

    @Test
    void getAndPutCarryTheEtag_andItChangesAfterTheUpdate() throws Exception {
        String afterGet = mvc.perform(get("/thing")).andExpect(status().isOk()).andExpect(header().exists("ETag"))
                .andReturn().getResponse().getHeader("ETag");
        String afterPut = mvc.perform(put("/thing")).andExpect(header().exists("ETag")).andReturn().getResponse()
                .getHeader("ETag");

        org.assertj.core.api.Assertions.assertThat(afterPut).isNotEqualTo(afterGet);
    }

    @Test
    void postPlainBodiesAndBodiesWithoutAnyDateCarryNoEtag() throws Exception {
        mvc.perform(post("/thing")).andExpect(header().doesNotExist("ETag"));
        mvc.perform(get("/plain")).andExpect(header().doesNotExist("ETag"));
        mvc.perform(get("/unversioned")).andExpect(header().doesNotExist("ETag"));
    }
}
