package com.planner.route_planner_api.feature.auth.register.dto;

import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record RegisterRequest(
    @NotBlank @Email @Size(max = 254)
    String email, 

    @NotBlank @Size(min = 8, max=72)
    String password, 

    @NotBlank
    String fullname,
    
    @NotBlank 
    String phone,

    // The sign-up checkbox. Missing or false is refused: no account without agreeing to the terms.
    // Boolean, not boolean: a missing field then fails validation with this message, not as unreadable JSON
    @NotNull(message = "You must accept the Terms of Service and Privacy Policy")
    @AssertTrue(message = "You must accept the Terms of Service and Privacy Policy")
    Boolean acceptTerms
) {
    @Override
    public String toString() {                  // never print the password
        return "RegisterRequest[email=" + email + ", password=***, fullname=" + fullname + ", phone=" + phone + "]";
    }
}
