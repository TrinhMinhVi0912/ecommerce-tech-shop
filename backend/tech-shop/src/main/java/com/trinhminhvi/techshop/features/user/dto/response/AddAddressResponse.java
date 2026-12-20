package com.trinhminhvi.techshop.features.user.dto.response;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class AddAddressResponse {

    private Integer addressId;

    private String addressLine;

    private String city;

    private String district;

    private boolean addressDefault;
}