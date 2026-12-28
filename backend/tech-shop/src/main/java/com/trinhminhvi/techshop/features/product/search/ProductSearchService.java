package com.trinhminhvi.techshop.features.product.search;

import java.util.List;
import java.util.Map;

import com.trinhminhvi.techshop.features.product.dto.response.SearchSuggestionsResponse;

public interface ProductSearchService {

    SearchSuggestionsResponse getSuggestions(String rawQuery);

    Map<String, List<SearchSuggestionsResponse.FacetValue>> getFacets(Integer categoryId);
}
