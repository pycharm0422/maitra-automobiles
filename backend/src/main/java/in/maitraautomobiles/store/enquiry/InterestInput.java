package in.maitraautomobiles.store.enquiry;

import in.maitraautomobiles.store.common.Phone;
import in.maitraautomobiles.store.common.Pincode;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/** The vehicle is empty when the customer has not decided yet. */
record InterestInput(
        Long vehicleId,
        @NotBlank(message = "Enter your name.") @Size(max = 120, message = "The name is too long.") String name,
        @NotBlank(message = "Enter your phone number.") @Pattern(regexp = Phone.PATTERN, message = Phone.MESSAGE) String phone,
        @NotBlank(message = "Enter your PIN code.") @Pattern(regexp = Pincode.PATTERN, message = Pincode.MESSAGE) String pincode) {}
