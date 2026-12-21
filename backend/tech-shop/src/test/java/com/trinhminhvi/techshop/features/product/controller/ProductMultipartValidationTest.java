package com.trinhminhvi.techshop.features.product.controller;

import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

import java.nio.charset.StandardCharsets;
import java.util.stream.Stream;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.AfterAll;
import jakarta.validation.Validation;
import jakarta.validation.ValidatorFactory;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import com.trinhminhvi.techshop.exception.GlobalExceptionHandler;
import com.trinhminhvi.techshop.features.product.service.ProductService;

class ProductMultipartValidationTest {
    private static ValidatorFactory validatorFactory;

    @BeforeAll
    static void openValidator() {
        validatorFactory = Validation.buildDefaultValidatorFactory();
    }

    @AfterAll
    static void closeValidator() {
        validatorFactory.close();
    }
    private static final String VALID = """
            {"name":"Laptop","description":"Example laptop","basePrice":100,
             "brandId":1,"categoryId":2,"thumbnailIndex":0,"thumbnail":"new_0",
             "variants":[{"price":100,"stock":2,"attributes":[{"attributeName":"RAM","attributeValue":"16GB"}]}]}
            """;
    private final ObjectMapper mapper = new ObjectMapper();
    private ProductService service;
    private MockMvc mvc;

    @BeforeEach
    void setUp() {
        service = mock(ProductService.class);
        mvc = MockMvcBuilders.standaloneSetup(
                new ProductAdminController(service, mapper, validatorFactory.getValidator()))
                .setControllerAdvice(new GlobalExceptionHandler()).build();
    }

    static Stream<Arguments> invalidFields() {
        return Stream.of(
                Arguments.of("name", "missing"),
                Arguments.of("name", "blank"),
                Arguments.of("description", "blank"),
                Arguments.of("basePrice", "null"),
                Arguments.of("brandId", "missing"),
                Arguments.of("categoryId", "null"),
                Arguments.of("variants", "empty"),
                Arguments.of("variantPrice", "null"),
                Arguments.of("variantStock", "null"),
                Arguments.of("attributes", "empty"));
    }

    private MockMultipartFile productPart(boolean update, String field, String value) throws Exception {
        ObjectNode body = (ObjectNode) mapper.readTree(VALID);
        body.remove(update ? "thumbnailIndex" : "thumbnail");
        ObjectNode variant = (ObjectNode) body.path("variants").get(0);
        if (field != null) switch (field) {
            case "variantPrice" -> variant.putNull("price");
            case "variantStock" -> variant.putNull("stock");
            case "attributes" -> variant.putArray("attributes");
            default -> {
                switch (value) {
                    case "missing" -> body.remove(field);
                    case "blank" -> body.put(field, "  ");
                    case "empty" -> body.putArray(field);
                    case "zero" -> body.put(field, 0);
                    case "negative" -> body.put(field, -1);
                    default -> body.putNull(field);
                }
            }
        }
        return new MockMultipartFile("product", "", MediaType.TEXT_PLAIN_VALUE,
                mapper.writeValueAsString(body).getBytes(StandardCharsets.UTF_8));
    }

    @Test
    void validCreateReachesService() throws Exception {
        mvc.perform(multipart("/admin/products").file(productPart(false, null, null)))
                .andExpect(status().isOk());
        verify(service).createProduct(any(), any());
    }

    @Test
    void validUpdateReachesService() throws Exception {
        mvc.perform(multipart(HttpMethod.PUT, "/admin/products/1").file(productPart(true, null, null)))
                .andExpect(status().isOk());
        verify(service).updateProduct(eq(1), any(), any());
    }

    // The proposed contract rejects invalid DTOs before calling the service.
    @ParameterizedTest(name = "create {0}: {1}")
    @MethodSource("invalidFields")
    void createValidatesProductPart(String field, String value) throws Exception {
        mvc.perform(multipart("/admin/products").file(productPart(false, field, value)))
                .andExpect(status().isBadRequest());
        verifyNoInteractions(service);
    }

    @ParameterizedTest(name = "update {0}: {1}")
    @MethodSource("invalidFields")
    void updateValidatesProductPart(String field, String value) throws Exception {
        mvc.perform(multipart(HttpMethod.PUT, "/admin/products/1").file(productPart(true, field, value)))
                .andExpect(status().isBadRequest());
        verifyNoInteractions(service);
    }

    @ParameterizedTest(name = "update rejects base price {0}")
    @org.junit.jupiter.params.provider.ValueSource(strings = {"zero", "negative"})
    void updateRejectsNonPositiveBasePrice(String value) throws Exception {
        mvc.perform(multipart(HttpMethod.PUT, "/admin/products/1").file(productPart(true, "basePrice", value)))
                .andExpect(status().isBadRequest());
        verifyNoInteractions(service);
    }
}
