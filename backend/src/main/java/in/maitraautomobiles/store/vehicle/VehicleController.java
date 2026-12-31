package in.maitraautomobiles.store.vehicle;

import java.time.Duration;
import java.util.List;
import org.springframework.http.CacheControl;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api")
class VehicleController {
    private final VehicleCatalog vehicles;
    private final PhotoService photos;

    VehicleController(VehicleCatalog vehicles, PhotoService photos) {
        this.vehicles = vehicles;
        this.photos = photos;
    }

    /** Gives every vehicle to the website. Calls VehicleCatalog.all. */
    @GetMapping("/vehicles")
    List<Vehicle> all() {
        return vehicles.all();
    }

    /** Gives one vehicle to its page. Calls VehicleCatalog.get. */
    @GetMapping("/vehicles/{id}")
    Vehicle one(@PathVariable long id) {
        return vehicles.get(id);
    }

    /** A photo never changes once it has a number, so browsers may keep it. Calls PhotoService.get. */
    @GetMapping("/images/{id}")
    ResponseEntity<byte[]> photo(@PathVariable long id) {
        var photo = photos.get(id);
        return ResponseEntity.ok().contentType(MediaType.parseMediaType(photo.contentType()))
                .cacheControl(CacheControl.maxAge(Duration.ofDays(365)).cachePublic().immutable()).body(photo.data());
    }
}
