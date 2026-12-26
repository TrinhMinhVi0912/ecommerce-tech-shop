package com.trinhminhvi.techshop.features.flashsale.entity;

import java.math.BigDecimal;

import com.trinhminhvi.techshop.features.product.entity.ProductVariant;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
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
@Entity
@Table(
        name = "flash_sale_items",
        uniqueConstraints = @UniqueConstraint(
                name = "uk_flash_sale_campaign_variant",
                columnNames = {"campaign_id", "variant_id"}
        )
)
public class FlashSaleItem {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "item_id")
    private Integer itemId;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "campaign_id", nullable = false)
    private FlashSaleCampaign campaign;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "variant_id", nullable = false)
    private ProductVariant variant;

    @Column(name = "sale_price", nullable = false, precision = 12, scale = 0)
    private BigDecimal salePrice;

    @Column(name = "quota", nullable = false)
    private Integer quota;

    @Column(name = "sold_count", nullable = false)
    @Builder.Default
    private Integer soldCount = 0;

    public int getRemainingQuota() {
        int q = quota != null ? quota : 0;
        int s = soldCount != null ? soldCount : 0;
        return Math.max(0, q - s);
    }
}
