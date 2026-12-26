package com.trinhminhvi.techshop.features.product.spec;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

import org.springframework.data.jpa.domain.Specification;

import com.trinhminhvi.techshop.features.product.dto.request.GetProductsRequest;
import com.trinhminhvi.techshop.features.product.entity.Attribute;
import com.trinhminhvi.techshop.features.product.entity.AttributeValue;
import com.trinhminhvi.techshop.features.product.entity.Product;
import com.trinhminhvi.techshop.features.product.entity.ProductSpec;
import com.trinhminhvi.techshop.features.product.entity.ProductVariant;
import com.trinhminhvi.techshop.features.product.entity.VariantAttribute;
import com.trinhminhvi.techshop.features.product.spec.ProductSpecNormalizer.NormalizedSpec;

import jakarta.persistence.criteria.Join;
import jakarta.persistence.criteria.Predicate;
import jakarta.persistence.criteria.Root;
import jakarta.persistence.criteria.Subquery;

/**
 * Builds dynamic JPA specifications for product search and configuration filtering.
 *
 * Semantics:
 * - Multiple values in the same spec group are combined with OR.
 * - Different spec groups are combined with AND.
 * - Products missing a filtered spec do not match.
 * - Spec filters match against normalized product_specs or active variant_attributes.
 */
public final class ProductSpecification {

    private ProductSpecification() {
    }

    public static Map<String, List<NormalizedSpec>> parseSpecFilters(GetProductsRequest request) {
        Map<String, Map<String, NormalizedSpec>> grouped = new LinkedHashMap<>();

        addValues(grouped, ProductSpecNormalizer.KEY_CPU, request.getCpu());
        addValues(grouped, ProductSpecNormalizer.KEY_RAM, request.getRam());
        addValues(grouped, ProductSpecNormalizer.KEY_GPU, request.getGpu());
        addValues(grouped, ProductSpecNormalizer.KEY_SCREEN, request.getScreen());
        addValues(grouped, ProductSpecNormalizer.KEY_STORAGE, request.getStorage());

        if (request.getSpec() != null) {
            for (String entry : request.getSpec()) {
                if (entry == null || entry.isBlank()) {
                    continue;
                }
                int colonIdx = entry.indexOf(':');
                if (colonIdx <= 0 || colonIdx == entry.length() - 1) {
                    continue;
                }
                String rawKey = entry.substring(0, colonIdx);
                String rawValues = entry.substring(colonIdx + 1);
                addValues(grouped, rawKey, List.of(rawValues));
            }
        }

        Map<String, List<NormalizedSpec>> result = new LinkedHashMap<>();
        grouped.forEach((k, v) -> {
            if (!v.isEmpty()) {
                result.put(k, new ArrayList<>(v.values()));
            }
        });
        return result;
    }

    private static void addValues(
            Map<String, Map<String, NormalizedSpec>> grouped,
            String rawKey,
            List<String> rawValues) {
        if (rawValues == null || rawValues.isEmpty()) {
            return;
        }
        String key = ProductSpecNormalizer.normalizeKey(rawKey);
        for (String item : rawValues) {
            if (item == null || item.isBlank()) {
                continue;
            }
            for (String token : item.split(",")) {
                String trimmed = token.trim();
                if (trimmed.isEmpty()) {
                    continue;
                }
                NormalizedSpec normalized = ProductSpecNormalizer.normalize(key, trimmed, false);
                grouped.computeIfAbsent(key, ignored -> new LinkedHashMap<>())
                        .putIfAbsent(normalized.normalizedValue(), normalized);
            }
        }
    }

    public static Specification<Product> withFilters(
            String search,
            BigDecimal minPrice,
            BigDecimal maxPrice,
            Integer brandId,
            Collection<Integer> categoryIds,
            Boolean isActive,
            Map<String, List<NormalizedSpec>> specFilters) {
        return (root, query, cb) -> {
            List<Predicate> predicates = new ArrayList<>();

            if (isActive != null) {
                predicates.add(cb.equal(root.get("isActive"), isActive));
            }

            if (search != null && !search.isBlank()) {
                String pattern = "%" + search.trim().toLowerCase(Locale.ROOT) + "%";
                predicates.add(cb.like(cb.lower(root.get("name")), pattern));
            }

            if (brandId != null) {
                predicates.add(cb.equal(root.get("brand").get("brandId"), brandId));
            }

            if (categoryIds != null && !categoryIds.isEmpty()) {
                predicates.add(root.get("category").get("categoryId").in(categoryIds));
            }

            if (minPrice != null) {
                predicates.add(cb.greaterThanOrEqualTo(root.get("basePrice"), minPrice));
            }

            if (maxPrice != null) {
                predicates.add(cb.lessThanOrEqualTo(root.get("basePrice"), maxPrice));
            }

            if (specFilters != null && !specFilters.isEmpty()) {
                for (Map.Entry<String, List<NormalizedSpec>> entry : specFilters.entrySet()) {
                    String specKey = entry.getKey();
                    List<NormalizedSpec> acceptedSpecs = entry.getValue();
                    if (acceptedSpecs == null || acceptedSpecs.isEmpty()) {
                        continue;
                    }

                    // OR within the same spec group via EXISTS on product_specs or active variant_attributes
                    Subquery<Integer> specSubquery = query.subquery(Integer.class);
                    Root<ProductSpec> ps = specSubquery.from(ProductSpec.class);
                    specSubquery.select(cb.literal(1));

                    List<Predicate> psValuePredicates = new ArrayList<>();
                    for (NormalizedSpec ns : acceptedSpecs) {
                        if (isPureNumericSpec(ns)) {
                            psValuePredicates.add(cb.and(
                                    cb.equal(ps.get("numericValue"), ns.numericValue()),
                                    cb.equal(ps.get("unit"), ns.unit())
                            ));
                        } else {
                            psValuePredicates.add(cb.equal(ps.get("normalizedValue"), ns.normalizedValue()));
                        }
                    }

                    specSubquery.where(
                            cb.equal(ps.get("product"), root),
                            cb.equal(ps.get("specKey"), specKey),
                            cb.or(psValuePredicates.toArray(new Predicate[0]))
                    );

                    Subquery<Integer> variantSubquery = query.subquery(Integer.class);
                    Root<ProductVariant> pv = variantSubquery.from(ProductVariant.class);
                    Join<ProductVariant, VariantAttribute> va = pv.join("variantAttributes");
                    Join<VariantAttribute, AttributeValue> av = va.join("attrValue");
                    Join<AttributeValue, Attribute> attr = av.join("attribute");
                    variantSubquery.select(cb.literal(1));

                    List<String> keyAliases = ProductSpecNormalizer.getAliasesForKey(specKey);
                    Set<String> rawLowerValues = new LinkedHashSet<>();
                    for (NormalizedSpec ns : acceptedSpecs) {
                        rawLowerValues.add(ns.specValue().toLowerCase(Locale.ROOT));
                        rawLowerValues.add(ns.normalizedValue().toLowerCase(Locale.ROOT));
                    }

                    variantSubquery.where(
                            cb.equal(pv.get("product"), root),
                            cb.isTrue(pv.get("isActive")),
                            cb.lower(cb.trim(attr.get("name"))).in(keyAliases),
                            cb.lower(cb.trim(av.get("value"))).in(rawLowerValues)
                    );

                    // AND across different spec groups; missing spec fails both EXISTS -> excluded
                    predicates.add(cb.or(cb.exists(specSubquery), cb.exists(variantSubquery)));
                }
            }

            return cb.and(predicates.toArray(new Predicate[0]));
        };
    }

    private static boolean isPureNumericSpec(NormalizedSpec ns) {
        if (ns.numericValue() == null || ns.unit() == null) {
            return false;
        }
        BigDecimal stripped = ns.numericValue().stripTrailingZeros();
        String expected = stripped.toPlainString() + " " + ns.unit();
        return expected.equals(ns.normalizedValue());
    }
}
