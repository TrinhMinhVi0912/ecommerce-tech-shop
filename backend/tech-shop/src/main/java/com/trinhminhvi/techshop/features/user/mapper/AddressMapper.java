package com.trinhminhvi.techshop.features.user.mapper;

import org.mapstruct.Mapper;

import com.trinhminhvi.techshop.features.user.dto.request.AddAddressRequest;
import com.trinhminhvi.techshop.features.user.dto.response.AddAddressResponse;
import com.trinhminhvi.techshop.features.user.dto.response.UpdateAddressResponse;
import com.trinhminhvi.techshop.features.user.entity.Address;

@Mapper(componentModel = "spring")
public interface AddressMapper {

    Address toAddress(AddAddressRequest request);

    AddAddressResponse toAddAddressResponse(Address address);

    UpdateAddressResponse toUpdateAddressResponse(Address address);

}
