package com.gymtracker;

import static org.hamcrest.Matchers.containsString;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestBuilders.formLogin;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;

/** The app with a password set, as it runs on Fly.io. */
@SpringBootTest(properties = {"gymtracker.username=lifter", "gymtracker.password=s3cret-pass"})
@AutoConfigureMockMvc
class LoginTest {

    @DynamicPropertySource
    static void props(DynamicPropertyRegistry registry) {
        registry.add(
                "spring.datasource.url",
                () ->
                        "jdbc:h2:mem:login;MODE=PostgreSQL;DATABASE_TO_LOWER=TRUE;DB_CLOSE_DELAY=-1;INIT=CREATE SCHEMA IF NOT EXISTS gym");
    }

    @Autowired
    MockMvc mvc;

    @Test
    void pagesRedirectToLoginButHealthAndAssetsAreOpen() throws Exception {
        for (String url : new String[] {"/", "/diet", "/export", "/weight"}) {
            mvc.perform(get(url)).andExpect(status().is3xxRedirection()).andExpect(redirectedUrlPattern("**/login"));
        }
        mvc.perform(get("/health"))
                .andExpect(status().isOk())
                .andExpect(content().string("ok"));
        mvc.perform(get("/login"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Sign in")));
        mvc.perform(get("/css/app.css")).andExpect(status().isOk());
    }

    @Test
    void correctPasswordSignsIn() throws Exception {
        mvc.perform(formLogin().user("lifter").password("s3cret-pass"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/"));
        mvc.perform(formLogin().user("lifter").password("wrong")).andExpect(redirectedUrl("/login?error"));
    }

    @Test
    void signedInPagesCarryTheCsrfTokenAndPostsWithoutItAreRejected() throws Exception {
        mvc.perform(get("/diet").with(user("lifter")))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("name=\"_csrf\"")))
                .andExpect(content().string(containsString("Sign out")));
        mvc.perform(post("/diet/toggle")
                        .with(user("lifter"))
                        .param("date", "2026-01-05")
                        .param("itemId", "1")
                        .param("taken", "true"))
                .andExpect(status().isForbidden());
        mvc.perform(post("/diet/toggle")
                        .with(user("lifter"))
                        .with(csrf())
                        .param("date", "2026-01-05")
                        .param("itemId", "1")
                        .param("taken", "true"))
                .andExpect(status().isOk());
    }
}
