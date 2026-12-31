package in.maitraautomobiles.store.booking;

import in.maitraautomobiles.store.common.Phone;
import in.maitraautomobiles.store.common.Pincode;
import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/** Who books, and where the vehicle goes. A customer who collects it at the store gives no address. */
record ContactDetails(
        @NotBlank(message = "Enter your name.") @Size(max = 120, message = "The name is too long.") String name,
        @NotBlank(message = "Enter your phone number.") @Pattern(regexp = Phone.PATTERN, message = Phone.MESSAGE) String phone,
        Boolean atStore,
        @Size(max = 500, message = "The address is too long.") String address,
        @Size(max = 80, message = "The city is too long.") String city,
        @Size(max = 80, message = "The state is too long.") String state,
        @Pattern(regexp = Pincode.PATTERN, message = Pincode.MESSAGE) String pincode) {

    /** An address that is not needed is dropped, whatever the form sent. */
    ContactDetails {
        atStore = atStore != null && atStore;
        address = needed(atStore, address);
        city = needed(atStore, city);
        state = needed(atStore, state);
        pincode = needed(atStore, pincode);
    }

    /** Checks the address, which only a delivery needs. Spring calls it when it validates the form. */
    @AssertTrue(message = "Enter your address.")
    boolean isAddressGiven() {
        return atStore || address != null;
    }

    /** Checks the city in the same way. */
    @AssertTrue(message = "Enter your city.")
    boolean isCityGiven() {
        return atStore || city != null;
    }

    /** Checks the state in the same way. */
    @AssertTrue(message = "Enter your state.")
    boolean isStateGiven() {
        return atStore || state != null;
    }

    /** Checks the PIN code in the same way. */
    @AssertTrue(message = "Enter your PIN code.")
    boolean isPincodeGiven() {
        return atStore || pincode != null;
    }

    /** Gives the text without spaces around it, or null when it is empty or not needed. */
    private static String needed(boolean atStore, String typed) {
        return atStore || typed == null || typed.isBlank() ? null : typed.trim();
    }
}
