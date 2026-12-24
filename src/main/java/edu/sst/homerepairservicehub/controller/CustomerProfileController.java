package edu.sst.homerepairservicehub.controller;

import edu.sst.homerepairservicehub.dto.CustomerProfileCreateRequest;
import edu.sst.homerepairservicehub.dto.CustomerProfilePatchRequest;
import edu.sst.homerepairservicehub.dto.CustomerProfileReplaceRequest;
import edu.sst.homerepairservicehub.dto.CustomerProfileResponse;
import edu.sst.homerepairservicehub.service.CustomerProfileService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/profiles")
public class CustomerProfileController {

    private final CustomerProfileService profileService;

    public CustomerProfileController(CustomerProfileService profileService) {
        this.profileService = profileService;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public CustomerProfileResponse create(@Valid @RequestBody CustomerProfileCreateRequest request) {
        return profileService.create(request);
    }

    @GetMapping
    public List<CustomerProfileResponse> findAll() {
        return profileService.findAll();
    }

    @GetMapping("/{id}")
    public CustomerProfileResponse findById(@PathVariable Long id) {
        return profileService.findById(id);
    }

    @PutMapping("/{id}")
    public CustomerProfileResponse replace(@PathVariable Long id,
                                 @Valid @RequestBody CustomerProfileReplaceRequest request) {
        return profileService.replace(id, request);
    }

    @PatchMapping("/{id}")
    public CustomerProfileResponse patch(@PathVariable Long id,
                               @Valid @RequestBody CustomerProfilePatchRequest request) {
        return profileService.patch(id, request);
    }

    @GetMapping("/search")
    public List<CustomerProfileResponse> searchByTag(@RequestParam @NotBlank String tag) {
        return profileService.searchByTag(tag);
    }
}
