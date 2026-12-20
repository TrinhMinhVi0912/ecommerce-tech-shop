package com.trinhminhvi.techshop.features.user.controller;

import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

import java.util.stream.Stream;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import com.trinhminhvi.techshop.exception.GlobalExceptionHandler;
import com.trinhminhvi.techshop.features.user.dto.response.AddAddressResponse;
import com.trinhminhvi.techshop.features.user.dto.response.UpdateAddressResponse;
import com.trinhminhvi.techshop.features.user.service.AddressService;
import com.trinhminhvi.techshop.security.CustomUserDetails;
import com.trinhminhvi.techshop.security.JwtService;

class AddressControllerTest {
    private static final String VALID = "{\"addressLine\":\"12 Main\",\"city\":\"Hanoi\",\"district\":\"Ba Dinh\"}";
    private final ObjectMapper mapper = new ObjectMapper();
    private AddressService service;
    private MockMvc mvc;

    @BeforeEach
    void setUp() {
        service = mock(AddressService.class);
        var user = mock(CustomUserDetails.class);
        when(user.getUserId()).thenReturn("user-1");
        mvc = MockMvcBuilders.standaloneSetup(new AddressController(mock(JwtService.class), service))
                .setCustomArgumentResolvers(new ControllerTestPrincipalResolver(user))
                .setControllerAdvice(new GlobalExceptionHandler()).build();
    }

    static Stream<Arguments> invalidFields() {
        return Stream.of("addressLine", "city", "district").flatMap(field -> Stream.of(
                Arguments.of(field, "missing"), Arguments.of(field, "null"), Arguments.of(field, "blank")));
    }

    private String invalidBody(String field, String value) throws Exception {
        ObjectNode body = (ObjectNode) mapper.readTree(VALID);
        switch (value) {
            case "missing" -> body.remove(field);
            case "null" -> body.putNull(field);
            default -> body.put(field, "  ");
        }
        return body.toString();
    }

    // POST /addresses
    @ParameterizedTest
    @ValueSource(booleans = {true, false})
    void addPassesDefaultChoice(boolean isDefault) throws Exception {
        when(service.addAddress(eq("user-1"), any())).thenReturn(AddAddressResponse.builder().addressId(2).build());
        mvc.perform(post("/addresses").contentType(MediaType.APPLICATION_JSON)
                .content(VALID.replace("}", ",\"defaultAddress\":" + isDefault + "}")))
                .andExpect(status().isOk()).andExpect(jsonPath("$.data.addressId").value(2));
        verify(service).addAddress(eq("user-1"), argThat(r -> r.isDefaultAddress() == isDefault));
    }

    @ParameterizedTest
    @MethodSource("invalidFields")
    void addRejectsInvalidField(String field, String value) throws Exception {
        mvc.perform(post("/addresses").contentType(MediaType.APPLICATION_JSON).content(invalidBody(field, value)))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.message").value(
                        org.hamcrest.Matchers.containsString(field)));
        verifyNoInteractions(service);
    }

    @Test
    void addReportsServiceFailure() throws Exception {
        when(service.addAddress(eq("user-1"), any())).thenThrow(new RuntimeException("User not found"));
        mvc.perform(post("/addresses").contentType(MediaType.APPLICATION_JSON).content(VALID))
                .andExpect(status().isBadRequest());
    }

    // PUT /addresses/{addressId}
    @ParameterizedTest
    @ValueSource(ints = {1, 4})
    void updatePassesId(int id) throws Exception {
        when(service.updateAddress(eq("user-1"), eq(id), any()))
                .thenReturn(UpdateAddressResponse.builder().addressId(id).build());
        mvc.perform(put("/addresses/{id}", id).contentType(MediaType.APPLICATION_JSON).content(VALID))
                .andExpect(status().isOk()).andExpect(jsonPath("$.data.addressId").value(id));
        verify(service).updateAddress(eq("user-1"), eq(id), argThat(r -> "Hanoi".equals(r.getCity())));
    }

    @ParameterizedTest
    @MethodSource("invalidFields")
    void updateRejectsInvalidField(String field, String value) throws Exception {
        mvc.perform(put("/addresses/2").contentType(MediaType.APPLICATION_JSON).content(invalidBody(field, value)))
                .andExpect(status().isBadRequest());
        verifyNoInteractions(service);
    }

    @Test
    void updateReportsMissingAddress() throws Exception {
        when(service.updateAddress(eq("user-1"), eq(99), any())).thenThrow(new RuntimeException("Address not found"));
        mvc.perform(put("/addresses/99").contentType(MediaType.APPLICATION_JSON).content(VALID))
                .andExpect(status().isBadRequest());
    }

    // DELETE /addresses/{addressId}
    @ParameterizedTest
    @ValueSource(ints = {1, 4})
    void deleteDelegatesId(int id) throws Exception {
        mvc.perform(delete("/addresses/{id}", id)).andExpect(status().isOk());
        verify(service).deleteAddress("user-1", id);
    }

    @Test
    void deleteReportsMissingAddress() throws Exception {
        doThrow(new RuntimeException("Address not found")).when(service).deleteAddress("user-1", 99);
        mvc.perform(delete("/addresses/99")).andExpect(status().isBadRequest());
    }

    // PATCH /addresses/{addressId}/default
    @ParameterizedTest
    @ValueSource(ints = {1, 4})
    void setDefaultDelegatesId(int id) throws Exception {
        mvc.perform(patch("/addresses/{id}/default", id)).andExpect(status().isOk());
        verify(service).setDefaultAddress("user-1", id);
    }

    @Test
    void setDefaultReportsMissingAddress() throws Exception {
        doThrow(new RuntimeException("Address not found")).when(service).setDefaultAddress("user-1", 99);
        mvc.perform(patch("/addresses/99/default")).andExpect(status().isBadRequest());
    }
}
