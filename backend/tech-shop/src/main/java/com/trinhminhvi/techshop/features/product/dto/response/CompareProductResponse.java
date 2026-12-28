package com.trinhminhvi.techshop.features.product.dto.response;

import java.util.List;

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
public class CompareProductResponse {

    private List<String> specKeys;

    private List<CompareItemResponse> products;

}
