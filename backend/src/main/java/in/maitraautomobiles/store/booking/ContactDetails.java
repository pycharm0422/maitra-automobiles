package in.maitraautomobiles.store.booking;

import in.maitraautomobiles.store.common.Phone;
import in.maitraautomobiles.store.common.Pincode;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

record ContactDetails(
        @NotBlank(message = "Enter your name.") @Size(max = 120, message = "The name is too long.") String name,
        @NotBlank(message = "Enter your phone number.") @Pattern(regexp = Phone.PATTERN, message = Phone.MESSAGE) String phone,
        @NotBlank(message = "Enter your address.") @Size(max = 500, message = "The address is too long.") String address,
        @NotBlank(message = "Enter your city.") @Size(max = 80, message = "The city is too long.") String city,
        @NotBlank(message = "Enter your state.") @Size(max = 80, message = "The state is too long.") String state,
        @NotBlank(message = "Enter your PIN code.")
        @Pattern(regexp = Pincode.PATTERN, message = Pincode.MESSAGE) String pincode) {}
