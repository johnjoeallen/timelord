package com.timelord.controller.security;

import static org.assertj.core.api.Assertions.assertThat;

import com.timelord.controller.support.AbstractIntegrationTest;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.web.client.TestRestTemplate;
import org.springframework.boot.web.client.RestTemplateBuilder;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;

class AuthIntegrationTest extends AbstractIntegrationTest {

    @Autowired
    private AppUserRepository users;
    @Autowired
    private PasswordEncoder encoder;
    @Autowired
    private org.springframework.core.env.Environment env;

    private TestRestTemplate anonymous() {
        // Plain client: no credentials, and no redirect following so the 302 is visible.
        return new TestRestTemplate(new RestTemplateBuilder(),
                null, null, TestRestTemplate.HttpClientOption.ENABLE_COOKIES);
    }

    private String url(String path) {
        return "http://localhost:" + env.getProperty("local.server.port") + path;
    }

    @Test
    void adminIsCreatedAtStartup() {
        AppUser admin = users.findByUsername("admin").orElseThrow();
        assertThat(encoder.matches(ADMIN_PASSWORD, admin.getPasswordHash())).isTrue();
        assertThat(admin.isMustChangePassword()).isFalse(); // password was configured, not generated
    }

    @Test
    void dashboardAndAdminApiRequireSignIn() {
        TestRestTemplate anon = anonymous();
        assertThat(anon.getForEntity(url("/api/v1/devices"), String.class).getStatusCode())
                .isEqualTo(HttpStatus.UNAUTHORIZED);
        assertThat(anon.getForEntity(url("/api/v1/schedules"), String.class).getStatusCode())
                .isEqualTo(HttpStatus.UNAUTHORIZED);
        var dashboard = anon.getForEntity(url("/"), String.class);
        assertThat(dashboard.getStatusCode().is3xxRedirection() || dashboard.getBody().contains("Sign in")).isTrue();
        assertThat(dashboard.getBody() == null || !dashboard.getBody().contains("Dashboard")).isTrue();
    }

    @Test
    void agentAndDiscoveryEndpointsStayOpen() {
        TestRestTemplate anon = anonymous();
        assertThat(anon.getForEntity(url("/api/v1/system/info"), String.class).getStatusCode())
                .isEqualTo(HttpStatus.OK);
        assertThat(anon.getForEntity(url("/actuator/health"), String.class).getStatusCode().value())
                .isIn(200, 503);
        assertThat(anon.getForEntity(url("/login"), String.class).getStatusCode()).isEqualTo(HttpStatus.OK);
    }

    @Test
    void wrongPasswordIsRejected() {
        TestRestTemplate bad = anonymous().withBasicAuth("admin", "nope");
        assertThat(bad.getForEntity(url("/api/v1/devices"), String.class).getStatusCode())
                .isEqualTo(HttpStatus.UNAUTHORIZED);
    }

    @Test
    void generatedPasswordForcesChangeBeforeAnythingElse() {
        AppUser forced = users.save(new AppUser("forced-" + System.nanoTime(), encoder.encode("generated-pw"), true));
        TestRestTemplate client = anonymous().withBasicAuth(forced.getUsername(), "generated-pw");
        assertThat(client.getForEntity(url("/api/v1/devices"), String.class).getStatusCode())
                .isEqualTo(HttpStatus.FORBIDDEN);
        users.delete(forced);
    }

    private org.springframework.util.MultiValueMap<String, String> form(String k, String v) {
        var m = new org.springframework.util.LinkedMultiValueMap<String, String>();
        m.add(k, v);
        return m;
    }

    /** Submits the public registration form the way a browser does: GET it, send back its CSRF token and session. */
    private org.springframework.http.ResponseEntity<String> register(String username) {
        TestRestTemplate browser = anonymous();
        var page = browser.getForEntity(url("/register"), String.class);
        var m = java.util.regex.Pattern.compile("name=\"_csrf\"[^>]*value=\"([^\"]+)\"").matcher(page.getBody());
        assertThat(m.find()).as("csrf token in form").isTrue();
        var headers = new org.springframework.http.HttpHeaders();
        headers.setContentType(org.springframework.http.MediaType.APPLICATION_FORM_URLENCODED);
        String cookie = page.getHeaders().getFirst(org.springframework.http.HttpHeaders.SET_COOKIE);
        if (cookie != null) {
            headers.add(org.springframework.http.HttpHeaders.COOKIE, cookie.split(";")[0]);
        }
        var body = form("username", username);
        body.add("_csrf", m.group(1));
        return browser.postForEntity(url("/register"), new org.springframework.http.HttpEntity<>(body, headers), String.class);
    }

    @Test
    void registrationNeedsAdminApprovalAndThenForcesPasswordChange() {
        String name = "newbie" + System.nanoTime();
        // Public, no password.
        assertThat(register(name).getStatusCode().is3xxRedirection()).isTrue();
        AppUser pending = users.findByUsername(name).orElseThrow();
        assertThat(pending.isPending()).isTrue();
        assertThat(pending.getPasswordHash()).isNull();

        // Cannot sign in while pending, with any password or none.
        assertThat(anonymous().withBasicAuth(name, "").getForEntity(url("/api/v1/devices"), String.class)
                .getStatusCode()).isEqualTo(HttpStatus.UNAUTHORIZED);

        // An ordinary signed-in user cannot approve; an admin can.
        AppUser plain = users.save(new AppUser("plain" + System.nanoTime(), encoder.encode("plain-pw-1"), false));
        assertThat(anonymous().withBasicAuth(plain.getUsername(), "plain-pw-1")
                .postForEntity(url("/users/" + pending.getId() + "/approve"), null, String.class)
                .getStatusCode()).isEqualTo(HttpStatus.FORBIDDEN);
        assertThat(users.findById(pending.getId()).orElseThrow().isPending()).isTrue();

        var approved = restTemplate.postForEntity("/users/" + pending.getId() + "/approve", null, String.class);
        assertThat(approved.getStatusCode().is3xxRedirection()).isTrue();
        AppUser live = users.findById(pending.getId()).orElseThrow();
        assertThat(live.isPending()).isFalse();
        assertThat(live.isMustChangePassword()).isTrue();
        assertThat(live.isAdmin()).isFalse();
        users.delete(live);
        users.delete(plain);
    }

    @Test
    void duplicateAndInvalidUsernamesAreRejected() {
        var dup = register("admin");
        assertThat(dup.getStatusCode().is3xxRedirection()).isTrue();
        assertThat(users.findAll().stream().filter(u -> u.getUsername().equals("admin"))).hasSize(1);
        var bad = register("a b");
        assertThat(bad.getStatusCode().is3xxRedirection()).isTrue();
        assertThat(users.findByUsername("a b")).isEmpty();
    }
}
