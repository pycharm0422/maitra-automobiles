package in.maitraautomobiles.store.cart;

import in.maitraautomobiles.store.auth.AppUser;
import in.maitraautomobiles.store.vehicle.Vehicle;
import java.util.List;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** Every call answers with the whole cart, so the page never has to guess what is in it. */
@RestController
@RequestMapping("/api/cart")
class CartController {
    private final CartService cart;

    CartController(CartService cart) {
        this.cart = cart;
    }

    /** Gives the vehicles in the customer's cart. Calls CartService.of. */
    @GetMapping
    List<Vehicle> show(@AuthenticationPrincipal AppUser user) {
        return cart.of(user.id());
    }

    /** Puts a vehicle in the cart. Calls CartService.add and CartService.of. */
    @PutMapping("/{vehicleId}")
    List<Vehicle> add(@PathVariable long vehicleId, @AuthenticationPrincipal AppUser user) {
        cart.add(user.id(), vehicleId);
        return cart.of(user.id());
    }

    /** Takes a vehicle out of the cart. Calls CartService.remove and CartService.of. */
    @DeleteMapping("/{vehicleId}")
    List<Vehicle> remove(@PathVariable long vehicleId, @AuthenticationPrincipal AppUser user) {
        cart.remove(user.id(), List.of(vehicleId));
        return cart.of(user.id());
    }
}
