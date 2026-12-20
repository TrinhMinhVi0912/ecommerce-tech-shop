package com.trinhminhvi.techshop.features.dashboard.dto.request;

import com.trinhminhvi.techshop.features.dashboard.enums.DashboardPeriod;

import jakarta.validation.constraints.NotNull;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class RevenueRequest {

    @NotNull
    @Builder.Default
    private DashboardPeriod type = DashboardPeriod.MONTH;

    private Integer year;

}