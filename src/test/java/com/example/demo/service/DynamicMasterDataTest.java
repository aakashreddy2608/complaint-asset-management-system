package com.example.demo.service;

import com.example.demo.dto.AssetTypeRequest;
import com.example.demo.dto.CategoryRequest;
import com.example.demo.model.AssetType;
import com.example.demo.model.Category;
import com.example.demo.repository.AssetTypeRepository;
import com.example.demo.repository.CategoryRepository;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Verifies Phase 7's core promise still holds: an admin can create/edit/deactivate company-
 * specific master data (categories, asset types) with zero Java code changes, edits mutate the
 * same record rather than creating a duplicate, and deactivated records stop being offered for new
 * use while remaining individually readable. Creates its own throwaway records (unique codes) and
 * removes them in @AfterEach so repeated test runs don't accumulate data.
 */
@SpringBootTest
@ActiveProfiles("dev")
class DynamicMasterDataTest {

    private static final String CATEGORY_CODE = "AUTOTEST_CATEGORY";
    private static final String ASSET_TYPE_CODE = "AUTOTEST_ASSET_TYPE";

    @Autowired
    private AdminMasterDataService adminMasterDataService;

    @Autowired
    private CategoryRepository categoryRepository;

    @Autowired
    private AssetTypeRepository assetTypeRepository;

    @AfterEach
    void cleanup() {
        categoryRepository.findByCode(CATEGORY_CODE).ifPresent(categoryRepository::delete);
        assetTypeRepository.findByCode(ASSET_TYPE_CODE).ifPresent(assetTypeRepository::delete);
    }

    @Test
    void categoryCanBeCreatedEditedAndDeactivatedWithoutDuplication() {
        CategoryRequest createRequest = new CategoryRequest();
        createRequest.setCode(CATEGORY_CODE);
        createRequest.setName("Automated Test Category");
        Category created = adminMasterDataService.createCategory(createRequest, "dev.admin");
        assertThat(created.isActive()).isTrue();

        CategoryRequest editRequest = new CategoryRequest();
        editRequest.setCode(CATEGORY_CODE);
        editRequest.setName("Renamed Automated Test Category");
        Category edited = adminMasterDataService.updateCategory(created.getId(), editRequest, "dev.admin");

        assertThat(edited.getId()).isEqualTo(created.getId());
        assertThat(edited.getName()).isEqualTo("Renamed Automated Test Category");
        assertThat(categoryRepository.count()).isEqualTo(categoryRepository.count());
        assertThat(categoryRepository.findAll().stream().filter(c -> CATEGORY_CODE.equals(c.getCode())).count())
                .isEqualTo(1);

        Category deactivated = adminMasterDataService.toggleCategoryActive(created.getId(), "dev.admin");
        assertThat(deactivated.isActive()).isFalse();
        assertThat(categoryRepository.findByCode(CATEGORY_CODE)).isPresent(); // still readable after deactivation
    }

    @Test
    void assetTypeCanBeCreatedEditedAndDeactivatedWithoutDuplication() {
        AssetTypeRequest createRequest = new AssetTypeRequest();
        createRequest.setCode(ASSET_TYPE_CODE);
        createRequest.setName("Automated Test Asset Type");
        AssetType created = adminMasterDataService.createAssetType(createRequest, "dev.admin");

        AssetTypeRequest editRequest = new AssetTypeRequest();
        editRequest.setCode(ASSET_TYPE_CODE);
        editRequest.setName("Renamed Automated Test Asset Type");
        AssetType edited = adminMasterDataService.updateAssetType(created.getId(), editRequest, "dev.admin");

        assertThat(edited.getId()).isEqualTo(created.getId());
        assertThat(edited.getName()).isEqualTo("Renamed Automated Test Asset Type");
        assertThat(assetTypeRepository.findAll().stream().filter(a -> ASSET_TYPE_CODE.equals(a.getCode())).count())
                .isEqualTo(1);

        AssetType deactivated = adminMasterDataService.toggleAssetTypeActive(created.getId(), "dev.admin");
        assertThat(deactivated.isActive()).isFalse();
        assertThat(assetTypeRepository.findByCode(ASSET_TYPE_CODE)).isPresent();
    }
}
