package edu.sst.homerepairservicehub.service;

import edu.sst.homerepairservicehub.dto.RepairRequestCreateRequest;
import edu.sst.homerepairservicehub.dto.RepairRequestPatchRequest;
import edu.sst.homerepairservicehub.dto.RepairRequestReplaceRequest;
import edu.sst.homerepairservicehub.dto.RepairRequestResponse;
import edu.sst.homerepairservicehub.entity.CustomerProfile;
import edu.sst.homerepairservicehub.entity.RepairRequest;
import edu.sst.homerepairservicehub.repository.CustomerProfileRepository;
import edu.sst.homerepairservicehub.repository.RepairRequestRepository;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;

@Service
@Transactional(readOnly = true)
public class RepairRequestService {

    private final RepairRequestRepository repairRequestRepository;
    private final CustomerProfileRepository profileRepository;

    public RepairRequestService(RepairRequestRepository repairRequestRepository,
                                CustomerProfileRepository profileRepository) {
        this.repairRequestRepository = repairRequestRepository;
        this.profileRepository = profileRepository;
    }

    @Transactional
    public RepairRequestResponse create(RepairRequestCreateRequest request) {
        RepairRequest repairRequest = new RepairRequest();
        repairRequest.setOwner(getOwner(request.ownerId()));
        repairRequest.setTitle(request.title());
        repairRequest.setDescription(request.description());
        repairRequest.setTags(TagNormalizer.normalize(request.tags()));
        return toResponse(repairRequestRepository.save(repairRequest));
    }

    public List<RepairRequestResponse> findAll() {
        return toResponses(repairRequestRepository.findAll(Sort.by("id")));
    }

    public RepairRequestResponse findById(Long id) {
        return toResponse(getRepairRequest(id));
    }

    @Transactional
    public RepairRequestResponse replace(Long id, RepairRequestReplaceRequest request) {
        RepairRequest repairRequest = getRepairRequest(id);
        repairRequest.setOwner(getOwner(request.ownerId()));
        repairRequest.setTitle(request.title());
        repairRequest.setDescription(request.description());
        repairRequest.setTags(TagNormalizer.normalize(request.tags()));
        return toResponse(repairRequestRepository.save(repairRequest));
    }

    @Transactional
    public RepairRequestResponse patch(Long id, RepairRequestPatchRequest request) {
        RepairRequest repairRequest = getRepairRequest(id);
        if (request.ownerId() != null) {
            repairRequest.setOwner(getOwner(request.ownerId()));
        }
        if (request.title() != null) {
            repairRequest.setTitle(request.title());
        }
        if (request.description() != null) {
            repairRequest.setDescription(request.description());
        }
        if (request.tags() != null) {
            repairRequest.setTags(TagNormalizer.normalize(request.tags()));
        }
        return toResponse(repairRequestRepository.save(repairRequest));
    }

    public List<RepairRequestResponse> searchByTag(String tag) {
        return toResponses(repairRequestRepository.findDistinctByTag(tag.strip()));
    }

    public List<RepairRequestResponse> findByOwnerId(Long ownerId) {
        // Without this check, an unknown owner would look like an owner with no requests.
        getOwner(ownerId);
        return toResponses(repairRequestRepository.findByOwner_Id(ownerId));
    }

    private RepairRequest getRepairRequest(Long id) {
        return repairRequestRepository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND,
                        "Repair request " + id + " was not found"));
    }

    private CustomerProfile getOwner(Long ownerId) {
        return profileRepository.findById(ownerId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND,
                        "Owner profile " + ownerId + " was not found"));
    }

    private List<RepairRequestResponse> toResponses(List<RepairRequest> repairRequests) {
        return repairRequests.stream().map(this::toResponse).toList();
    }

    private RepairRequestResponse toResponse(RepairRequest repairRequest) {
        return new RepairRequestResponse(
                repairRequest.getId(),
                repairRequest.getTitle(),
                repairRequest.getDescription(),
                TagNormalizer.sorted(repairRequest.getTags()),
                repairRequest.getOwner().getId());
    }
}
