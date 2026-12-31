package in.maitraautomobiles.store.booking;

import in.maitraautomobiles.store.common.Phone;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

/** What an admin fills in to ask a customer for a payment. The amount is in whole rupees. */
record RequestInput(
        @NotBlank(message = "Enter the customer's name.") @Size(max = 120, message = "The name is too long.") String name,
        @NotBlank(message = "Enter the customer's phone number.") @Pattern(regexp = Phone.PATTERN, message = Phone.MESSAGE) String phone,
        @Email(message = "Enter a valid email.") @Size(max = 254, message = "Enter a valid email.") String email,
        @NotNull(message = "Choose a vehicle.") Long vehicleId,
        @NotNull(message = "Enter the amount.") @Positive(message = "Enter the amount.") Long amount,
        @NotNull(message = "Choose how the customer will pay.") PayMethod payMethod) {

    RequestInput {
        email = email == null || email.isBlank() ? null : email.strip().toLowerCase(java.util.Locale.ROOT);
    }
}
