package com.example.demo.web;

import com.example.demo.dto.TicketCreateRequest;
import com.example.demo.dto.TicketCreateResponse;
import com.example.demo.exception.TicketIdGenerationException;
import com.example.demo.exception.TicketValidationException;
import com.example.demo.model.Asset;
import com.example.demo.model.AssetType;
import com.example.demo.model.Category;
import com.example.demo.model.Department;
import com.example.demo.model.Location;
import com.example.demo.model.User;
import com.example.demo.model.enums.AssetStatus;
import com.example.demo.model.enums.TicketPriority;
import com.example.demo.repository.AssetRepository;
import com.example.demo.repository.AssetTypeRepository;
import com.example.demo.repository.CategoryRepository;
import com.example.demo.repository.DepartmentRepository;
import com.example.demo.repository.LocationRepository;
import com.example.demo.repository.UserRepository;
import com.example.demo.service.TicketService;
import jakarta.annotation.PostConstruct;
import jakarta.enterprise.context.RequestScoped;
import jakarta.faces.application.FacesMessage;
import jakarta.faces.context.FacesContext;
import jakarta.inject.Inject;
import jakarta.inject.Named;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.util.StringUtils;

import java.util.List;
import java.util.stream.Collectors;

@Named
@RequestScoped
public class RaiseTicketBean {

    @Inject
    private TicketService ticketService;

    @Inject
    private DepartmentRepository departmentRepository;

    @Inject
    private CategoryRepository categoryRepository;

    @Inject
    private AssetTypeRepository assetTypeRepository;

    @Inject
    private LocationRepository locationRepository;

    @Inject
    private AssetRepository assetRepository;

    @Inject
    private UserRepository userRepository;

    private TicketCreateRequest request = new TicketCreateRequest();
    private List<Department> departments;
    private List<Category> categories;
    private List<AssetType> assetTypes;
    private List<Location> locations;
    private List<Asset> assets;
    private String currentUserName;
    private String resultTicketId;

    @PostConstruct
    public void init() {
        // Display-only: the authenticated username is resolved to a real name purely for the
        // user's own confirmation. It is never sent back to the server as part of the request -
        // TicketService independently re-derives the actual user from SecurityContextHolder, so
        // this value cannot be used to raise a ticket as someone else.
        String username = SecurityContextHolder.getContext().getAuthentication().getName();
        currentUserName = userRepository.findByUsername(username)
                .map(User::getName)
                .orElse(username);

        departments = departmentRepository.findByActiveTrue();
        categories = categoryRepository.findByActiveTrue();
        assetTypes = assetTypeRepository.findByActiveTrue();
        locations = locationRepository.findByActiveTrue();
        assets = eligibleAssets(request.getAssetTypeId());
    }

    // Invoked by raise-ticket.xhtml's <p:ajax> on the Asset Type dropdown so the Asset dropdown
    // always reflects only assets of the newly selected type - a previously selected asset from a
    // different type is cleared rather than silently left in place (it would no longer even be an
    // option in the refreshed list).
    public void onAssetTypeChange() {
        request.setAssetId(null);
        assets = eligibleAssets(request.getAssetTypeId());
    }

    // RETIRED/LOST assets are no longer in active service and must not be offered for a new
    // complaint - the user picks from real, currently-registered assets only, never types an
    // asset ID by hand (see raise-ticket.xhtml). TicketService independently re-checks this
    // server-side, so a forged request can't bypass it by skipping the dropdown. When a specific
    // asset type is selected, the list is further narrowed to that type only - queried directly
    // from MongoDB via AssetRepository, never hardcoded and never filtered client-side.
    private List<Asset> eligibleAssets(String assetTypeId) {
        List<Asset> pool = StringUtils.hasText(assetTypeId)
                ? assetRepository.findByAssetTypeId(assetTypeId)
                : assetRepository.findAll();
        return pool.stream()
                .filter(asset -> asset.getCurrentStatus() != AssetStatus.RETIRED
                        && asset.getCurrentStatus() != AssetStatus.LOST)
                .collect(Collectors.toList());
    }

    public void submit() {
        try {
            String username = SecurityContextHolder.getContext().getAuthentication().getName();
            TicketCreateResponse response = ticketService.createTicket(request, username);
            resultTicketId = response.getTicketId();
        } catch (TicketValidationException ex) {
            addError(ex.getMessage());
        } catch (TicketIdGenerationException ex) {
            addError("Unable to generate a complaint ID right now. Please try again.");
        } catch (Exception ex) {
            addError("Something went wrong while submitting your complaint. Please try again.");
        }
    }

    private void addError(String detail) {
        FacesContext.getCurrentInstance().addMessage(null,
                new FacesMessage(FacesMessage.SEVERITY_ERROR, "Could not submit complaint", detail));
    }

    public TicketCreateRequest getRequest() {
        return request;
    }

    public List<Department> getDepartments() {
        return departments;
    }

    public List<Category> getCategories() {
        return categories;
    }

    public List<AssetType> getAssetTypes() {
        return assetTypes;
    }

    public List<Location> getLocations() {
        return locations;
    }

    public List<Asset> getAssets() {
        return assets;
    }

    public String getCurrentUserName() {
        return currentUserName;
    }

    public TicketPriority[] getPriorities() {
        return TicketPriority.values();
    }

    public String getResultTicketId() {
        return resultTicketId;
    }
}
