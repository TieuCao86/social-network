package com.socialnetwork;

import org.junit.jupiter.api.Test;
import org.springframework.modulith.core.ApplicationModules;
import org.springframework.modulith.docs.Documenter;

/**
 * Kiểm tra cấu trúc modular monolith bằng Spring Modulith (không cần Spring context):
 * - không có vòng phụ thuộc giữa các module;
 * - module chỉ dùng phần @NamedInterface (api/...) của module khác, không đụng internal.
 */
class ModularityTest {

    private final ApplicationModules modules =
            ApplicationModules.of(SocialNetworkApplication.class);

    @Test
    void verifiesModularStructure() {
        // In danh sách module và phụ thuộc ra log để dễ đọc khi test fail
        System.out.println(modules);

        modules.verify();
    }

    @Test
    void writesModuleDiagrams() {
        // Sinh sơ đồ PlantUML vào target/spring-modulith-docs
        new Documenter(modules)
                .writeModulesAsPlantUml()
                .writeIndividualModulesAsPlantUml();
    }
}
