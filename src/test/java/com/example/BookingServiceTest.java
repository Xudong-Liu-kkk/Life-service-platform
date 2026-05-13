package com.example;

import com.example.common.BusinessException;
import com.example.common.RedisTokenUtil;
import com.example.module.booking.dto.BookingCreateDTO;
import com.example.module.booking.service.BookingService;
import com.example.module.booking.vo.BookingVO;
import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;

import java.time.LocalDateTime;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest
@ActiveProfiles("test")
@DirtiesContext(classMode = DirtiesContext.ClassMode.AFTER_CLASS)
@TestMethodOrder(MethodOrderer.OrderAnnotation.class)
class BookingServiceTest {

    @Autowired private BookingService bookingService;
    @Autowired private com.example.module.merchant.service.MerchantService merchantService;
    @Autowired private com.example.module.merchant.mapper.MerchantMapper merchantMapper;
    @Autowired private com.example.module.merchant.mapper.CategoryMapper categoryMapper;
    @MockBean private RedisTokenUtil redisTokenUtil;

    @DynamicPropertySource
    static void overrideDb(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", () ->
                "jdbc:h2:mem:testdb_booking;MODE=MySQL;DB_CLOSE_DELAY=-1;NON_KEYWORDS=USER");
    }

    private static Long bookingId;
    private static Long merchantOwnerId = 100L;

    @Test @Order(1) @DisplayName("准备——创建商家")
    void setUp() {
        var cat = new com.example.module.merchant.entity.Category();
        cat.setName("测试"); cat.setSortOrder(1);
        categoryMapper.insert(cat);

        var dto = new com.example.module.merchant.dto.MerchantCreateDTO();
        dto.setName("预约测试店"); dto.setCategoryId(1L); dto.setAddress("测试"); dto.setPhone("010-00001111");
        var vo = merchantService.create(dto, merchantOwnerId);
        var m = merchantMapper.selectById(vo.getId());
        m.setStatus(1);
        merchantMapper.updateById(m);
    }

    @Test @Order(2) @DisplayName("用户预约")
    void testCreate() {
        BookingCreateDTO dto = new BookingCreateDTO();
        dto.setMerchantId(1L);
        dto.setBookingTime(LocalDateTime.now().plusDays(1).withHour(18).withMinute(0));
        dto.setGuestCount(4);
        dto.setContactName("张三");
        dto.setContactPhone("13800001111");
        dto.setRemark("靠窗位置");

        BookingVO vo = bookingService.create(dto, 1L);
        assertNotNull(vo.getId());
        assertEquals(0, vo.getStatus());
        assertEquals("张三", vo.getContactName());
        bookingId = vo.getId();
    }

    @Test @Order(2) @DisplayName("我的预约列表")
    void testMyBookings() {
        List<BookingVO> list = bookingService.listMyBookings(1L);
        assertEquals(1, list.size());
    }

    @Test @Order(4) @DisplayName("商家确认预约")
    void testUpdateStatus() {
        bookingService.updateStatus(bookingId, 1, merchantOwnerId);

        List<BookingVO> list = bookingService.listMyBookings(1L);
        assertEquals(1, list.get(0).getStatus());
    }

    @Test @Order(5) @DisplayName("非商家无权操作")
    void testNoPermission() {
        assertThrows(BusinessException.class, () ->
                bookingService.updateStatus(bookingId, 2, 999L));
    }
}
