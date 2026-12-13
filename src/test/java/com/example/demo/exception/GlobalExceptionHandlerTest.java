package com.example.demo.exception;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import jakarta.validation.ConstraintViolationException;
import jakarta.validation.Valid;
import jakarta.validation.Validation;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Checks that every exception is rendered as {"status","error","message"} with the right HTTP code.
 * Uses a tiny controller defined in this file, so it does not depend on the other modules.
 */
class GlobalExceptionHandlerTest {

    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.standaloneSetup(new ThrowingController())
                .setControllerAdvice(new GlobalExceptionHandler())
                .build();
    }

    @Test
    void invalidBodyReturns400WithFieldMessage() throws Exception {
        mockMvc.perform(post("/test/validate")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"creditScore\":851,\"pin\":\"abcd\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.error").value("Bad Request"))
                .andExpect(jsonPath("$.message", containsString("creditScore")))
                .andExpect(jsonPath("$.message", containsString("pin")));
    }

    @Test
    void fieldNameIsNotRepeatedWhenTheMessageAlreadyStartsWithIt() throws Exception {
        mockMvc.perform(post("/test/validate")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"creditScore\":100,\"pin\":\"1234\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("creditScore must be at least 300"));
    }

    @ParameterizedTest
    @ValueSource(strings = {"12", "12345", "abcd"})
    void badPinReturns400(String pin) throws Exception {
        mockMvc.perform(post("/test/validate")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"creditScore\":700,\"pin\":\"" + pin + "\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message", containsString("pin")));
    }

    @Test
    void missingRequiredFieldReturns400() throws Exception {
        mockMvc.perform(post("/test/validate")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"creditScore\":700}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message", containsString("pin")));
    }

    @Test
    void validBodyIsAccepted() throws Exception {
        mockMvc.perform(post("/test/validate")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"creditScore\":700,\"pin\":\"0123\"}"))
                .andExpect(status().isOk());
    }

    @Test
    void malformedJsonReturns400() throws Exception {
        mockMvc.perform(post("/test/validate")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"creditScore\":"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.message").value("Malformed or missing JSON request body"));
    }

    @Test
    void missingBodyReturns400() throws Exception {
        mockMvc.perform(post("/test/validate").contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("Bad Request"));
    }

    @Test
    void wrongTypeInNumberFieldReturns400() throws Exception {
        mockMvc.perform(post("/test/validate")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"creditScore\":\"abc\",\"pin\":\"1234\"}"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void duplicateApplicationReturns409() throws Exception {
        mockMvc.perform(get("/test/duplicate"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.status").value(409))
                .andExpect(jsonPath("$.error").value("Conflict"))
                .andExpect(jsonPath("$.message").value("Applicant already has an approved application"));
    }

    @Test
    void cardAlreadyActiveReturns409() throws Exception {
        mockMvc.perform(get("/test/already-active"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.status").value(409))
                .andExpect(jsonPath("$.message").value("Card is already active"));
    }

    @Test
    void cardNotFoundReturns404() throws Exception {
        mockMvc.perform(get("/test/not-found"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404))
                .andExpect(jsonPath("$.error").value("Not Found"))
                .andExpect(jsonPath("$.message").value("Card not found: 42"));
    }

    @Test
    void constraintViolationReturns400() throws Exception {
        mockMvc.perform(get("/test/constraint"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message", containsString("pin")));
    }

    @Test
    void unexpectedExceptionReturns500WithoutLeakingDetails() throws Exception {
        mockMvc.perform(get("/test/boom"))
                .andExpect(status().isInternalServerError())
                .andExpect(jsonPath("$.status").value(500))
                .andExpect(jsonPath("$.error").value("Internal Server Error"))
                .andExpect(jsonPath("$.message", not(containsString("secret"))));
    }

    @Test
    void unsupportedMethodKeepsItsOwnStatusInsteadOfFallingIntoCatchAll() throws Exception {
        mockMvc.perform(delete("/test/boom"))
                .andExpect(status().isMethodNotAllowed())
                .andExpect(jsonPath("$.status").value(405))
                .andExpect(jsonPath("$.error").value("Method Not Allowed"));
    }

    // ------------------------------------------------------------------ test fixtures

    record Payload(
            @NotNull @Min(value = 300, message = "creditScore must be at least 300") @Max(850) Integer creditScore,
            @NotBlank @Pattern(regexp = "^\\d{4}$", message = "must be exactly 4 digits") String pin) {}

    @RestController
    @RequestMapping("/test")
    static class ThrowingController {

        @PostMapping("/validate")
        String validate(@Valid @RequestBody Payload payload) {
            return "ok";
        }

        @GetMapping("/duplicate")
        String duplicate() {
            throw new DuplicateApplicationException("Applicant already has an approved application");
        }

        @GetMapping("/already-active")
        String alreadyActive() {
            throw new CardAlreadyActiveException("Card is already active");
        }

        @GetMapping("/not-found")
        String notFound() {
            throw new CardNotFoundException("Card not found: 42");
        }

        @GetMapping("/constraint")
        String constraint() {
            var validator = Validation.buildDefaultValidatorFactory().getValidator();
            throw new ConstraintViolationException(validator.validate(new Payload(700, "x")));
        }

        @GetMapping("/boom")
        String boom() {
            throw new IllegalStateException("secret internal detail");
        }
    }
}