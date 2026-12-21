package com.trinhminhvi.techshop.features.user.dto.request;

import jakarta.validation.constraints.AssertTrue;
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
public class UpdateProfileUserRequest {
    private String fullName;
    private String phone;

    @AssertTrue(message = "Provide at least one non-blank profile field")
    public boolean isValidUpdate() {
        return (fullName != null || phone != null)
                && (fullName == null || !fullName.isBlank())
                && (phone == null || !phone.isBlank());
    }
}
