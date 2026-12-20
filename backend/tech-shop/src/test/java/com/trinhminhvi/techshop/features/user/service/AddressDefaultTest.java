package com.trinhminhvi.techshop.features.user.service;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import com.trinhminhvi.techshop.features.user.dto.request.AddAddressRequest;
import com.trinhminhvi.techshop.features.user.dto.request.UpdateAddressRequest;
import com.trinhminhvi.techshop.features.user.entity.Address;
import com.trinhminhvi.techshop.features.user.entity.User;
import com.trinhminhvi.techshop.features.user.mapper.AddressMapper;
import com.trinhminhvi.techshop.features.user.repository.AddressRepository;
import com.trinhminhvi.techshop.features.user.repository.UserRepository;
import com.trinhminhvi.techshop.features.user.service.impl.AddressServiceImpl;

@ExtendWith(MockitoExtension.class)
class AddressDefaultTest {
    @Mock private UserRepository users;
    @Mock private AddressRepository addresses;
    @Mock private AddressMapper mapper;
    @InjectMocks private AddressServiceImpl service;
    private User user;

    @BeforeEach
    void setUp() {
        user = User.builder().userId("user-1").build();
        when(users.findById("user-1")).thenReturn(Optional.of(user));
    }

    @ParameterizedTest
    @CsvSource({"false, false, true, false", "false, true, true, false",
            "true, false, false, false", "true, true, true, true"})
    void addingAddressSetsDefaultAccordingToExistingAddresses(
            boolean hasAddress, boolean requestedDefault, boolean expectedDefault, boolean clearsOldDefault) {
        var request = AddAddressRequest.builder().addressLine("12 Main").city("Hanoi")
                .district("Ba Dinh").defaultAddress(requestedDefault).build();
        var address = Address.builder().defaultAddress(requestedDefault).build();
        when(mapper.toAddress(request)).thenReturn(address);
        when(addresses.existsByUser(user)).thenReturn(hasAddress);
        when(addresses.save(address)).thenReturn(address);

        service.addAddress("user-1", request);

        assertSame(user, address.getUser());
        assertEquals(expectedDefault, address.isDefaultAddress());
        verify(addresses).save(address);
        verify(addresses, times(clearsOldDefault ? 1 : 0)).clearDefaultAddress(user);
    }

    @Test
    void deletingDefaultPromotesNextAddress() {
        var current = Address.builder().addressId(1).defaultAddress(true).build();
        var next = Address.builder().addressId(2).defaultAddress(false).build();
        when(addresses.findByAddressIdAndUser(1, user)).thenReturn(Optional.of(current));
        when(addresses.findFirstByUserAndAddressIdNotOrderByAddressIdAsc(user, 1)).thenReturn(Optional.of(next));

        service.deleteAddress("user-1", 1);

        verify(addresses).delete(current);
        assertTrue(next.isDefaultAddress());
        verify(addresses).save(next);
    }

    @Test
    void deletingLastDefaultNeedsNoReplacement() {
        var current = Address.builder().addressId(1).defaultAddress(true).build();
        when(addresses.findByAddressIdAndUser(1, user)).thenReturn(Optional.of(current));
        when(addresses.findFirstByUserAndAddressIdNotOrderByAddressIdAsc(user, 1)).thenReturn(Optional.empty());
        service.deleteAddress("user-1", 1);
        verify(addresses).delete(current);
        verify(addresses, never()).save(any());
    }

    @Test
    void deletingNonDefaultDoesNotChangeOtherAddresses() {
        var current = Address.builder().addressId(2).defaultAddress(false).build();
        when(addresses.findByAddressIdAndUser(2, user)).thenReturn(Optional.of(current));
        service.deleteAddress("user-1", 2);
        verify(addresses).delete(current);
        verify(addresses, never()).findFirstByUserAndAddressIdNotOrderByAddressIdAsc(any(), any());
        verify(addresses, never()).save(any());
    }

    @ParameterizedTest
    @CsvSource({"true, false", "false, true"})
    void settingDefaultOnlyWritesWhenItChanges(boolean alreadyDefault, boolean writes) {
        var address = Address.builder().addressId(2).defaultAddress(alreadyDefault).build();
        when(addresses.findByAddressIdAndUser(2, user)).thenReturn(Optional.of(address));
        service.setDefaultAddress("user-1", 2);
        assertTrue(address.isDefaultAddress());
        verify(addresses, times(writes ? 1 : 0)).clearDefaultAddress(user);
        verify(addresses, times(writes ? 1 : 0)).save(address);
    }

    @Test
    void updatingAddressPreservesDefaultFlag() {
        var address = Address.builder().addressId(1).defaultAddress(true).build();
        var request = UpdateAddressRequest.builder().addressLine("34 Main").city("Hue").district("Center").build();
        when(addresses.findByAddressIdAndUser(1, user)).thenReturn(Optional.of(address));
        when(addresses.save(address)).thenReturn(address);
        service.updateAddress("user-1", 1, request);
        assertEquals("34 Main", address.getAddressLine());
        assertEquals("Hue", address.getCity());
        assertEquals("Center", address.getDistrict());
        assertTrue(address.isDefaultAddress());
        verify(addresses, never()).clearDefaultAddress(any());
    }
}
