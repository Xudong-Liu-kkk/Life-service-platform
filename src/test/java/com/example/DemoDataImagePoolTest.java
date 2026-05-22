package com.example;

import com.example.config.DemoDataInitializer;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class DemoDataImagePoolTest {

    @Test
    @DisplayName("每个演示分类都有多张本地商户封面可轮换")
    @SuppressWarnings("unchecked")
    void everyDemoCategoryHasMultipleLocalMerchantCovers() {
        DemoDataInitializer initializer = new DemoDataInitializer(null, null, null, null,
                null, null, null, null, null, null);

        for (String category : List.of("美食", "酒店", "休闲娱乐", "购物", "生活服务", "运动健身", "教育培训", "医疗健康")) {
            List<String> pool = (List<String>) ReflectionTestUtils.invokeMethod(initializer, "merchantCoverPool", category);

            assertTrue(pool.size() >= 4, category + " 至少需要 4 张封面，避免列表里整屏同图");
            assertTrue(pool.stream().allMatch(path -> path.startsWith("/demo-covers/")), category + " 封面必须使用本地静态资源");
            assertFalse(pool.contains(legacyCategoryCover(category)), category + " 不应该只退回分类图标");
        }
    }

    private String legacyCategoryCover(String category) {
        return switch (category) {
            case "酒店" -> "/demo-covers/hotel.svg";
            case "休闲娱乐" -> "/demo-covers/entertainment.svg";
            case "购物" -> "/demo-covers/shopping.svg";
            case "生活服务" -> "/demo-covers/life-service.svg";
            case "运动健身" -> "/demo-covers/fitness.svg";
            case "教育培训" -> "/demo-covers/education.svg";
            case "医疗健康" -> "/demo-covers/health.svg";
            default -> "/demo-covers/food.svg";
        };
    }
}
