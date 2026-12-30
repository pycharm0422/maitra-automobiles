package in.maitraautomobiles.store.enquiry;

import in.maitraautomobiles.store.common.Phone;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

record EnquiryInput(
        Long vehicleId,
        @NotBlank(message = "Enter your name.") @Size(max = 120, message = "The name is too long.") String name,
        @NotBlank(message = "Enter your phone number.") @Pattern(regexp = Phone.PATTERN, message = Phone.MESSAGE) String phone,
        @Email(message = "Enter a valid email.") @Size(max = 254, message = "Enter a valid email.") String email,
        @NotBlank(message = "Enter your question.") @Size(max = 2000, message = "The message is too long.") String message) {}
