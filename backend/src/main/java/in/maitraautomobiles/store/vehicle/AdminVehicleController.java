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

    @PostMapping
    Vehicle create(@Valid @RequestBody VehicleInput in) {
        return vehicles.create(in);
    }

    @PutMapping("/{id}")
    Vehicle update(@PathVariable long id, @Valid @RequestBody VehicleInput in) {
        return vehicles.update(id, in);
    }

    @DeleteMapping("/{id}")
    void delete(@PathVariable long id) {
        vehicles.delete(id);
    }

    @PostMapping("/{id}/images")
    Vehicle addPhoto(@PathVariable long id, @RequestParam MultipartFile file) throws IOException {
        return photos.add(id, file.getBytes());
    }

    @DeleteMapping("/{id}/images/{photoId}")
    Vehicle removePhoto(@PathVariable long id, @PathVariable long photoId) {
        return photos.remove(id, photoId);
    }
}
