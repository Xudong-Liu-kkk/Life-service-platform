package com.example;

import com.baomidou.mybatisplus.core.conditions.Wrapper;
import com.example.config.DemoDataInitializer;
import com.example.dto.MerchantCreateDTO;
import com.example.entity.Category;
import com.example.entity.Coupon;
import com.example.entity.GroupPackage;
import com.example.entity.Merchant;
import com.example.entity.Post;
import com.example.entity.Review;
import com.example.entity.SeckillCoupon;
import com.example.entity.User;
import com.example.mapper.CategoryMapper;
import com.example.mapper.CouponMapper;
import com.example.mapper.GroupPackageMapper;
import com.example.mapper.MerchantMapper;
import com.example.mapper.PostMapper;
import com.example.mapper.ReviewMapper;
import com.example.mapper.SeckillCouponMapper;
import com.example.mapper.UserMapper;
import com.example.service.MerchantService;
import com.example.service.UserService;
import com.example.vo.MerchantVO;
import com.example.vo.UserVO;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicLong;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class DemoDataInitializerTest {

    @Test
    @DisplayName("开发示例数据会为商户补齐套餐、优惠券、秒杀券和多条评价")
    void seedsRichMerchantRelatedData() {
        UserService userService = mock(UserService.class);
        MerchantService merchantService = mock(MerchantService.class);
        CategoryMapper categoryMapper = mock(CategoryMapper.class);
        MerchantMapper merchantMapper = mock(MerchantMapper.class);
        PostMapper postMapper = mock(PostMapper.class);
        ReviewMapper reviewMapper = mock(ReviewMapper.class);
        GroupPackageMapper groupPackageMapper = mock(GroupPackageMapper.class);
        CouponMapper couponMapper = mock(CouponMapper.class);
        SeckillCouponMapper seckillCouponMapper = mock(SeckillCouponMapper.class);
        UserMapper userMapper = mock(UserMapper.class);

        Category category = new Category();
        category.setId(1L);
        category.setName("美食");
        when(categoryMapper.selectList(any())).thenReturn(List.of(category));
        when(categoryMapper.selectById(1L)).thenReturn(category);
        when(merchantMapper.selectList(any(Wrapper.class))).thenReturn(List.of());
        when(merchantMapper.selectCount(any())).thenReturn(0L);
        when(groupPackageMapper.selectCount(any())).thenReturn(0L);
        when(couponMapper.selectCount(any())).thenReturn(0L);
        when(couponMapper.selectOne(any())).thenReturn(null);
        when(seckillCouponMapper.selectCount(any())).thenReturn(0L);
        when(reviewMapper.selectCount(any())).thenReturn(0L);
        when(userMapper.selectOne(any())).thenReturn(null);
        when(userService.register(any())).thenReturn(UserVO.builder().id(10L).build());
        when(merchantService.create(any(MerchantCreateDTO.class), any())).thenReturn(MerchantVO.builder().id(100L).build());
        AtomicLong couponIds = new AtomicLong(200L);
        org.mockito.Mockito.when(couponMapper.insert(any(Coupon.class))).thenAnswer(invocation -> {
            Coupon coupon = invocation.getArgument(0);
            coupon.setId(couponIds.getAndIncrement());
            return 1;
        });
        Merchant storedMerchant = new Merchant();
        storedMerchant.setId(100L);
        storedMerchant.setCategoryId(1L);
        storedMerchant.setName("海风海鲜");
        storedMerchant.setLatitude(new BigDecimal("39.904200"));
        storedMerchant.setLongitude(new BigDecimal("116.407400"));
        when(merchantMapper.selectById(100L)).thenReturn(storedMerchant);

        DemoDataInitializer initializer = new DemoDataInitializer(userService, merchantService, categoryMapper,
                merchantMapper, postMapper, reviewMapper, groupPackageMapper, couponMapper, seckillCouponMapper, userMapper);

        initializer.init();

        org.mockito.ArgumentCaptor<GroupPackage> packageCaptor = org.mockito.ArgumentCaptor.forClass(GroupPackage.class);
        org.mockito.ArgumentCaptor<Coupon> couponCaptor = org.mockito.ArgumentCaptor.forClass(Coupon.class);
        org.mockito.ArgumentCaptor<SeckillCoupon> seckillCaptor = org.mockito.ArgumentCaptor.forClass(SeckillCoupon.class);
        org.mockito.ArgumentCaptor<Review> reviewCaptor = org.mockito.ArgumentCaptor.forClass(Review.class);
        org.mockito.ArgumentCaptor<Post> postCaptor = org.mockito.ArgumentCaptor.forClass(Post.class);

        org.mockito.Mockito.verify(groupPackageMapper, org.mockito.Mockito.atLeast(2)).insert(packageCaptor.capture());
        org.mockito.Mockito.verify(couponMapper, org.mockito.Mockito.atLeast(2)).insert(couponCaptor.capture());
        org.mockito.Mockito.verify(seckillCouponMapper, org.mockito.Mockito.atLeast(1)).insert(seckillCaptor.capture());
        org.mockito.Mockito.verify(reviewMapper, org.mockito.Mockito.atLeast(3)).insert(reviewCaptor.capture());
        org.mockito.Mockito.verify(postMapper, org.mockito.Mockito.atLeast(1)).insert(postCaptor.capture());

        assertThat(packageCaptor.getAllValues()).allMatch(item -> item.getMerchantId().equals(100L));
        assertThat(couponCaptor.getAllValues()).anyMatch(item -> item.getCouponType() == 0);
        assertThat(couponCaptor.getAllValues()).anyMatch(item -> item.getCouponType() == 1);
        assertThat(seckillCaptor.getValue().getCouponId()).isNotNull();
        assertThat(reviewCaptor.getAllValues()).extracting(Review::getContent)
                .anyMatch(content -> String.valueOf(content).contains("海鲜"));
        assertThat(postCaptor.getValue().getCoverImage())
                .startsWith("/demo-covers/");
    }

    @Test
    @DisplayName("开发示例用户已存在时复用用户，避免手机号唯一键导致启动失败")
    void reusesExistingDemoUserByPhone() {
        UserService userService = mock(UserService.class);
        MerchantService merchantService = mock(MerchantService.class);
        CategoryMapper categoryMapper = mock(CategoryMapper.class);
        MerchantMapper merchantMapper = mock(MerchantMapper.class);
        PostMapper postMapper = mock(PostMapper.class);
        ReviewMapper reviewMapper = mock(ReviewMapper.class);
        GroupPackageMapper groupPackageMapper = mock(GroupPackageMapper.class);
        CouponMapper couponMapper = mock(CouponMapper.class);
        SeckillCouponMapper seckillCouponMapper = mock(SeckillCouponMapper.class);
        UserMapper userMapper = mock(UserMapper.class);

        Category category = new Category();
        category.setId(1L);
        category.setName("美食");
        User existingUser = new User();
        existingUser.setId(77L);
        existingUser.setPhone("13010000037");

        when(categoryMapper.selectList(any())).thenReturn(List.of(category));
        when(categoryMapper.selectById(1L)).thenReturn(category);
        when(merchantMapper.selectList(any(Wrapper.class))).thenReturn(List.of());
        when(merchantMapper.selectOne(any())).thenReturn(null);
        when(userMapper.selectOne(any())).thenReturn(existingUser);
        when(merchantService.create(any(MerchantCreateDTO.class), any())).thenReturn(MerchantVO.builder().id(100L).build());
        Merchant storedMerchant = new Merchant();
        storedMerchant.setId(100L);
        storedMerchant.setCategoryId(1L);
        storedMerchant.setName("海风海鲜");
        storedMerchant.setUserId(77L);
        when(merchantMapper.selectById(100L)).thenReturn(storedMerchant);
        when(groupPackageMapper.selectCount(any())).thenReturn(1L);
        when(couponMapper.selectOne(any())).thenReturn(new Coupon());
        when(reviewMapper.selectCount(any())).thenReturn(3L);
        when(postMapper.selectCount(any())).thenReturn(1L);

        DemoDataInitializer initializer = new DemoDataInitializer(userService, merchantService, categoryMapper,
                merchantMapper, postMapper, reviewMapper, groupPackageMapper, couponMapper, seckillCouponMapper, userMapper);

        initializer.init();

        org.mockito.Mockito.verify(userService, org.mockito.Mockito.never()).register(any());
        org.mockito.Mockito.verify(merchantService, org.mockito.Mockito.atLeastOnce())
                .create(any(MerchantCreateDTO.class), org.mockito.Mockito.eq(77L));
    }

    @Test
    @DisplayName("开发示例数据会修复旧商户的不稳定封面图")
    void replacesUnstableLegacyMerchantCovers() {
        UserService userService = mock(UserService.class);
        MerchantService merchantService = mock(MerchantService.class);
        CategoryMapper categoryMapper = mock(CategoryMapper.class);
        MerchantMapper merchantMapper = mock(MerchantMapper.class);
        PostMapper postMapper = mock(PostMapper.class);
        ReviewMapper reviewMapper = mock(ReviewMapper.class);
        GroupPackageMapper groupPackageMapper = mock(GroupPackageMapper.class);
        CouponMapper couponMapper = mock(CouponMapper.class);
        SeckillCouponMapper seckillCouponMapper = mock(SeckillCouponMapper.class);
        UserMapper userMapper = mock(UserMapper.class);

        Category food = new Category();
        food.setId(1L);
        food.setName("美食");
        Merchant legacyBakery = new Merchant();
        legacyBakery.setId(7L);
        legacyBakery.setName("谷香烘焙");
        legacyBakery.setCategoryId(1L);
        legacyBakery.setCoverImage("https://images.unsplash.com/photo-1509440159590-4c6cb4f8f8f5?auto=format&fit=crop&w=800&q=80");

        when(categoryMapper.selectList(any())).thenReturn(List.of(food));
        when(categoryMapper.selectById(1L)).thenReturn(food);
        when(merchantMapper.selectList(any(Wrapper.class))).thenReturn(List.of(legacyBakery));
        when(merchantMapper.selectOne(any())).thenReturn(legacyBakery);
        when(groupPackageMapper.selectCount(any())).thenReturn(1L);
        when(couponMapper.selectOne(any())).thenReturn(new Coupon());
        when(reviewMapper.selectCount(any())).thenReturn(3L);
        when(postMapper.selectCount(any())).thenReturn(1L);
        List<String> coverSnapshots = new ArrayList<>();
        org.mockito.Mockito.when(merchantMapper.updateById(any(Merchant.class))).thenAnswer(invocation -> {
            Merchant merchant = invocation.getArgument(0);
            coverSnapshots.add(merchant.getName() + "=" + merchant.getCoverImage());
            return 1;
        });

        DemoDataInitializer initializer = new DemoDataInitializer(userService, merchantService, categoryMapper,
                merchantMapper, postMapper, reviewMapper, groupPackageMapper, couponMapper, seckillCouponMapper, userMapper);

        initializer.init();

        assertThat(coverSnapshots).contains("谷香烘焙=/demo-covers/bakery.svg");
    }

    @Test
    @DisplayName("开发示例商户保留模板图片区分度，不把同分类商户统一替换成分类图")
    void keepsDistinctTemplateMerchantCovers() {
        UserService userService = mock(UserService.class);
        MerchantService merchantService = mock(MerchantService.class);
        CategoryMapper categoryMapper = mock(CategoryMapper.class);
        MerchantMapper merchantMapper = mock(MerchantMapper.class);
        PostMapper postMapper = mock(PostMapper.class);
        ReviewMapper reviewMapper = mock(ReviewMapper.class);
        GroupPackageMapper groupPackageMapper = mock(GroupPackageMapper.class);
        CouponMapper couponMapper = mock(CouponMapper.class);
        SeckillCouponMapper seckillCouponMapper = mock(SeckillCouponMapper.class);
        UserMapper userMapper = mock(UserMapper.class);

        Category food = new Category();
        food.setId(1L);
        food.setName("美食");
        Merchant first = new Merchant();
        first.setId(101L);
        first.setName("海风海鲜");
        first.setCategoryId(1L);
        first.setUserId(77L);
        Merchant second = new Merchant();
        second.setId(102L);
        second.setName("拾味小馆");
        second.setCategoryId(1L);
        second.setUserId(78L);

        when(categoryMapper.selectList(any())).thenReturn(List.of(food));
        when(categoryMapper.selectById(1L)).thenReturn(food);
        when(merchantMapper.selectList(any(Wrapper.class))).thenReturn(List.of());
        when(merchantMapper.selectOne(any()))
                .thenReturn(first)
                .thenReturn(second);
        when(postMapper.selectCount(any())).thenReturn(1L);
        when(groupPackageMapper.selectCount(any())).thenReturn(1L);
        when(couponMapper.selectOne(any())).thenReturn(new Coupon());
        when(reviewMapper.selectCount(any())).thenReturn(3L);

        List<String> coverSnapshots = new ArrayList<>();
        org.mockito.Mockito.when(merchantMapper.updateById(any(Merchant.class))).thenAnswer(invocation -> {
            Merchant merchant = invocation.getArgument(0);
            coverSnapshots.add(merchant.getName() + "=" + merchant.getCoverImage());
            return 1;
        });

        DemoDataInitializer initializer = new DemoDataInitializer(userService, merchantService, categoryMapper,
                merchantMapper, postMapper, reviewMapper, groupPackageMapper, couponMapper, seckillCouponMapper, userMapper);

        initializer.init();

        assertThat(coverSnapshots)
                .anyMatch(snapshot -> snapshot.startsWith("海风海鲜=/demo-covers/food-"))
                .anyMatch(snapshot -> snapshot.startsWith("拾味小馆=/demo-covers/food-"));
        assertThat(coverSnapshots.stream()
                .filter(snapshot -> snapshot.contains("海风海鲜=") || snapshot.contains("拾味小馆="))
                .map(snapshot -> snapshot.substring(snapshot.indexOf('=') + 1))
                .distinct()
                .count()).isGreaterThan(1);
    }

    @Test
    @DisplayName("开发示例数据会把误写成分类图的旧商户恢复为模板封面")
    void restoresLegacyCategoryMerchantCoverToTemplateCover() {
        UserService userService = mock(UserService.class);
        MerchantService merchantService = mock(MerchantService.class);
        CategoryMapper categoryMapper = mock(CategoryMapper.class);
        MerchantMapper merchantMapper = mock(MerchantMapper.class);
        PostMapper postMapper = mock(PostMapper.class);
        ReviewMapper reviewMapper = mock(ReviewMapper.class);
        GroupPackageMapper groupPackageMapper = mock(GroupPackageMapper.class);
        CouponMapper couponMapper = mock(CouponMapper.class);
        SeckillCouponMapper seckillCouponMapper = mock(SeckillCouponMapper.class);
        UserMapper userMapper = mock(UserMapper.class);

        Category food = new Category();
        food.setId(1L);
        food.setName("美食");
        Merchant merchant = new Merchant();
        merchant.setId(101L);
        merchant.setName("海风海鲜");
        merchant.setCategoryId(1L);
        merchant.setUserId(77L);
        merchant.setCoverImage("/demo-covers/food.svg");

        when(categoryMapper.selectList(any())).thenReturn(List.of(food));
        when(categoryMapper.selectById(1L)).thenReturn(food);
        when(merchantMapper.selectList(any(Wrapper.class))).thenReturn(List.of(merchant));
        when(merchantMapper.selectOne(any())).thenReturn(merchant);
        when(postMapper.selectCount(any())).thenReturn(1L);
        when(groupPackageMapper.selectCount(any())).thenReturn(1L);
        when(couponMapper.selectOne(any())).thenReturn(new Coupon());
        when(reviewMapper.selectCount(any())).thenReturn(3L);

        List<String> coverSnapshots = new ArrayList<>();
        org.mockito.Mockito.when(merchantMapper.updateById(any(Merchant.class))).thenAnswer(invocation -> {
            Merchant updated = invocation.getArgument(0);
            coverSnapshots.add(updated.getCoverImage());
            return 1;
        });

        DemoDataInitializer initializer = new DemoDataInitializer(userService, merchantService, categoryMapper,
                merchantMapper, postMapper, reviewMapper, groupPackageMapper, couponMapper, seckillCouponMapper, userMapper);

        initializer.init();

        assertThat(coverSnapshots)
                .anyMatch(cover -> cover.startsWith("/demo-covers/food-"));
    }

    @Test
    @DisplayName("开发示例数据会修复旧笔记的不稳定封面图")
    void replacesUnstableLegacyPostCovers() {
        UserService userService = mock(UserService.class);
        MerchantService merchantService = mock(MerchantService.class);
        CategoryMapper categoryMapper = mock(CategoryMapper.class);
        MerchantMapper merchantMapper = mock(MerchantMapper.class);
        PostMapper postMapper = mock(PostMapper.class);
        ReviewMapper reviewMapper = mock(ReviewMapper.class);
        GroupPackageMapper groupPackageMapper = mock(GroupPackageMapper.class);
        CouponMapper couponMapper = mock(CouponMapper.class);
        SeckillCouponMapper seckillCouponMapper = mock(SeckillCouponMapper.class);
        UserMapper userMapper = mock(UserMapper.class);

        Category food = new Category();
        food.setId(1L);
        food.setName("美食");
        Merchant merchant = new Merchant();
        merchant.setId(100L);
        merchant.setName("谷香烘焙");
        merchant.setCategoryId(1L);
        merchant.setUserId(77L);
        Post legacyPost = new Post();
        legacyPost.setId(900L);
        legacyPost.setMerchantId(100L);
        legacyPost.setCoverImage("https://images.unsplash.com/broken.jpg");
        legacyPost.setImages("[\"https://images.unsplash.com/broken.jpg\"]");

        when(categoryMapper.selectList(any())).thenReturn(List.of(food));
        when(categoryMapper.selectById(1L)).thenReturn(food);
        when(merchantMapper.selectList(any(Wrapper.class))).thenReturn(List.of(merchant));
        when(merchantMapper.selectOne(any())).thenReturn(merchant);
        when(merchantMapper.selectById(100L)).thenReturn(merchant);
        when(postMapper.selectCount(any())).thenReturn(1L);
        when(postMapper.selectList(any(Wrapper.class))).thenReturn(List.of(legacyPost));
        when(groupPackageMapper.selectCount(any())).thenReturn(1L);
        when(couponMapper.selectOne(any())).thenReturn(new Coupon());
        when(reviewMapper.selectCount(any())).thenReturn(3L);

        DemoDataInitializer initializer = new DemoDataInitializer(userService, merchantService, categoryMapper,
                merchantMapper, postMapper, reviewMapper, groupPackageMapper, couponMapper, seckillCouponMapper, userMapper);

        initializer.init();

        org.mockito.Mockito.verify(postMapper, org.mockito.Mockito.atLeastOnce())
                .updateById(org.mockito.ArgumentMatchers.<Post>argThat(post ->
                        post.getCoverImage().startsWith("/demo-covers/")
                                && post.getImages().contains(post.getCoverImage())
                                && !post.getCoverImage().contains("food.svg")));
    }
}
