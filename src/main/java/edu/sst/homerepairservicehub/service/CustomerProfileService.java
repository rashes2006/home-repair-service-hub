package edu.sst.homerepairservicehub.service;

import edu.sst.homerepairservicehub.dto.CustomerProfileCreateRequest;
import edu.sst.homerepairservicehub.dto.CustomerProfilePatchRequest;
import edu.sst.homerepairservicehub.dto.CustomerProfileReplaceRequest;
import edu.sst.homerepairservicehub.dto.CustomerProfileResponse;
import edu.sst.homerepairservicehub.entity.CustomerProfile;
import edu.sst.homerepairservicehub.repository.CustomerProfileRepository;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;
import java.util.Locale;

@Service
@Transactional(readOnly = true)
public class CustomerProfileService {

    private final CustomerProfileRepository profileRepository;

    public CustomerProfileService(CustomerProfileRepository profileRepository) {
        this.profileRepository = profileRepository;
    }

    @Transactional
    public CustomerProfileResponse create(CustomerProfileCreateRequest request) {
        CustomerProfile profile = new CustomerProfile();
        changeEmail(profile, request.email());
        profile.setName(request.name());
        profile.setDescription(request.description());
        profile.setTags(TagNormalizer.normalize(request.tags()));
        return save(profile);
    }

    public List<CustomerProfileResponse> findAll() {
        return toResponses(profileRepository.findAll(Sort.by("id")));
    }

    public CustomerProfileResponse findById(Long id) {
        return toResponse(getProfile(id));
    }

    @Transactional
    public CustomerProfileResponse replace(Long id, CustomerProfileReplaceRequest request) {
        CustomerProfile profile = getProfile(id);
        changeEmail(profile, request.email());
        profile.setName(request.name());
        profile.setDescription(request.description());
        profile.setTags(TagNormalizer.normalize(request.tags()));
        return save(profile);
    }

    @Transactional
    public CustomerProfileResponse patch(Long id, CustomerProfilePatchRequest request) {
        CustomerProfile profile = getProfile(id);
        if (request.email() != null) {
            changeEmail(profile, request.email());
        }
        if (request.name() != null) {
            profile.setName(request.name());
        }
        if (request.description() != null) {
            profile.setDescription(request.description());
        }
        if (request.tags() != null) {
            profile.setTags(TagNormalizer.normalize(request.tags()));
        }
        return save(profile);
    }

    public List<CustomerProfileResponse> searchByTag(String tag) {
        return toResponses(profileRepository.findDistinctByTag(tag.strip()));
    }

    private CustomerProfile getProfile(Long id) {
        return profileRepository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND,
                        "Customer profile " + id + " was not found"));
    }

    /** A profile may keep its own email, but may not take one used by another profile. */
    private void changeEmail(CustomerProfile profile, String newEmail) {
        profileRepository.findByEmailIgnoreCase(newEmail)
                .filter(existing -> !existing.getId().equals(profile.getId()))
                .ifPresent(existing -> {
                    throw emailConflict();
                });
        profile.setEmail(newEmail.toLowerCase(Locale.ROOT));
    }

    private CustomerProfileResponse save(CustomerProfile profile) {
        try {
            return toResponse(profileRepository.saveAndFlush(profile));
        } catch (DataIntegrityViolationException e) {
            // Two requests can both pass the check above; the unique constraint stops the second.
            throw emailConflict();
        }
    }

    private ResponseStatusException emailConflict() {
        return new ResponseStatusException(HttpStatus.CONFLICT, "Contact email is already in use");
    }

    private List<CustomerProfileResponse> toResponses(List<CustomerProfile> profiles) {
        return profiles.stream().map(this::toResponse).toList();
    }

    private CustomerProfileResponse toResponse(CustomerProfile profile) {
        return new CustomerProfileResponse(
                profile.getId(),
                profile.getName(),
                profile.getEmail(),
                profile.getDescription(),
                TagNormalizer.sorted(profile.getTags()));
    }
}
