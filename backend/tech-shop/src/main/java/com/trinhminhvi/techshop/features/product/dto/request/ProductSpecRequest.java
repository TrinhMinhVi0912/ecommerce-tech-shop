package com.trinhminhvi.techshop.features.product.dto.request;

import jakarta.validation.constraints.NotBlank;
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
public class ProductSpecRequest {

    @NotBlank(message = "Spec key is required")
    private String key;

    @NotBlank(message = "Spec value is required")
    private String value;
}
