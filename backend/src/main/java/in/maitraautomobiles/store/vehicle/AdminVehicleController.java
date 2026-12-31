package in.maitraautomobiles.store.vehicle;

import jakarta.validation.Valid;
import java.io.IOException;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

@RestController
@RequestMapping("/api/admin/vehicles")
class AdminVehicleController {
    private final VehicleService vehicles;
    private final PhotoService photos;

    AdminVehicleController(VehicleService vehicles, PhotoService photos) {
        this.vehicles = vehicles;
        this.photos = photos;
    }

    /** Adds a vehicle. Calls VehicleService.create. */
    @PostMapping
    Vehicle create(@Valid @RequestBody VehicleInput in) {
        return vehicles.create(in);
    }

    /** Changes a vehicle. Calls VehicleService.update. */
    @PutMapping("/{id}")
    Vehicle update(@PathVariable long id, @Valid @RequestBody VehicleInput in) {
        return vehicles.update(id, in);
    }

    /** Takes a vehicle off the website. Calls VehicleService.delete. */
    @DeleteMapping("/{id}")
    void delete(@PathVariable long id) {
        vehicles.delete(id);
    }

    /** Adds one photo to a vehicle. Calls PhotoService.add. */
    @PostMapping("/{id}/images")
    Vehicle addPhoto(@PathVariable long id, @RequestParam MultipartFile file) throws IOException {
        return photos.add(id, file.getBytes());
    }

    /** Deletes one photo of a vehicle. Calls PhotoService.remove. */
    @DeleteMapping("/{id}/images/{photoId}")
    Vehicle removePhoto(@PathVariable long id, @PathVariable long photoId) {
        return photos.remove(id, photoId);
    }
}
