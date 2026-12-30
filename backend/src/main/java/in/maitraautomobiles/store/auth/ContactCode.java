package in.maitraautomobiles.store.auth;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;

/** An email or mobile number, with the code that proves it belongs to the sender. */
record ContactCode(@NotBlank(message = AuthController.NO_CONTACT) String contact,
                   @NotNull(message = AuthController.NO_CODE)
                   @Pattern(regexp = "\\d{6}", message = AuthController.NO_CODE) String code) {}
