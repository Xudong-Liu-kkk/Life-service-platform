package com.example.config;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.example.dto.MerchantCreateDTO;
import com.example.dto.RegisterDTO;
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
import jakarta.annotation.PostConstruct;
import org.springframework.context.annotation.DependsOn;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.List;

/**
 * 开发环境示例数据。
 */
@Component
@Profile("dev")
@DependsOn("seckillSchemaMigration")
public class DemoDataInitializer {

    private static final int TARGET_PER_CATEGORY = 15;

    private final UserService userService;
    private final MerchantService merchantService;
    private final CategoryMapper categoryMapper;
    private final MerchantMapper merchantMapper;
    private final PostMapper postMapper;
    private final ReviewMapper reviewMapper;
    private final GroupPackageMapper groupPackageMapper;
    private final CouponMapper couponMapper;
    private final SeckillCouponMapper seckillCouponMapper;
    private final UserMapper userMapper;

    public DemoDataInitializer(UserService userService,
                               MerchantService merchantService,
                               CategoryMapper categoryMapper,
                               MerchantMapper merchantMapper,
                               PostMapper postMapper,
                               ReviewMapper reviewMapper,
                               GroupPackageMapper groupPackageMapper,
                               CouponMapper couponMapper,
                               SeckillCouponMapper seckillCouponMapper,
                               UserMapper userMapper) {
        this.userService = userService;
        this.merchantService = merchantService;
        this.categoryMapper = categoryMapper;
        this.merchantMapper = merchantMapper;
        this.postMapper = postMapper;
        this.reviewMapper = reviewMapper;
        this.groupPackageMapper = groupPackageMapper;
        this.couponMapper = couponMapper;
        this.seckillCouponMapper = seckillCouponMapper;
        this.userMapper = userMapper;
    }

    @PostConstruct
    public void init() {
        ensureBenchmarkUser();
        fillMissingOrUnstableMerchantCovers();
        seed();
    }

    private void ensureBenchmarkUser() {
        // 给压测和联调准备一个固定账号，避免 JMeter 默认手机号在不同环境下不存在。
        registerDemoUser("benchmark_seckill", "13800000000");
    }

    private void fillMissingOrUnstableMerchantCovers() {
        List<Merchant> merchants = merchantMapper.selectList(new LambdaQueryWrapper<Merchant>());
        for (Merchant merchant : merchants) {
            if (!needsStableDemoCover(merchant.getCoverImage(), merchant.getName())) {
                continue;
            }
            Category category = merchant.getCategoryId() == null ? null : categoryMapper.selectById(merchant.getCategoryId());
            String categoryName = category == null ? "" : category.getName();
            MerchantTemplate template = findTemplateByName(categoryName, merchant.getName());
            merchant.setCoverImage(template == null
                    ? stableCoverImage(merchant.getName(), categoryName)
                    : merchantCoverImage(template.name(), template.coverImage(), categoryName));
            merchantMapper.updateById(merchant);
        }
    }

    private void seed() {
        List<Category> categories = categoryMapper.selectList(null);
        for (Category category : categories) {
            List<MerchantTemplate> templates = merchantTemplates(category.getName());
            for (int i = 0; i < Math.min(TARGET_PER_CATEGORY, templates.size()); i++) {
                MerchantTemplate template = templates.get(i);
                int seedIndex = i + 1;
                Merchant merchant = findMerchantByName(template.name());
                Long ownerId;
                if (merchant == null) {
                    ownerId = registerDemoUser(ownerUsername(category.getName(), seedIndex),
                            demoPhone(category.getId(), seedIndex));
                    Long merchantId = createMerchant(category, template, ownerId).getId();
                    merchant = merchantMapper.selectById(merchantId);
                } else {
                    ownerId = merchant.getUserId();
                }
                polishMerchant(merchant, template);
                createDemoPost(merchant.getId(), ownerId, category.getName(), seedIndex,
                        postCoverImage(category.getName(), template.images(), template.coverImage(), seedIndex));
                createDemoReviews(merchant.getId(), ownerId, category.getName(), seedIndex);
                createDemoPackages(merchant.getId(), category.getName(), seedIndex);
                createDemoCoupons(merchant.getId(), category.getName(), seedIndex);
            }
        }
        fixUnstablePostImages();
    }

    private MerchantVO createMerchant(Category category, MerchantTemplate template, Long ownerId) {
        MerchantCreateDTO dto = new MerchantCreateDTO();
        dto.setName(template.name());
        dto.setCategoryId(category.getId());
        dto.setAddress(normalizeAddress(category.getName(), template.address()));
        dto.setPhone(template.phone());
        dto.setOpeningTime(template.openingTime());
        dto.setClosingTime(template.closingTime());
        dto.setDescription(template.description());
        dto.setCoverImage(merchantCoverImage(template.name(), template.coverImage(), category.getName()));
        dto.setLatitude(template.latitude());
        dto.setLongitude(template.longitude());
        return merchantService.create(dto, ownerId);
    }

    private Merchant findMerchantByName(String name) {
        return merchantMapper.selectOne(new LambdaQueryWrapper<Merchant>()
                .eq(Merchant::getName, name)
                .last("LIMIT 1"));
    }

    private MerchantTemplate findTemplateByName(String categoryName, String merchantName) {
        return merchantTemplates(categoryName).stream()
                .filter(template -> template.name().equals(merchantName))
                .findFirst()
                .orElse(null);
    }

    private void polishMerchant(Merchant merchant, MerchantTemplate template) {
        if (merchant == null) {
            return;
        }
        merchant.setStatus(1);
        merchant.setOpeningTime(template.openingTime());
        merchant.setClosingTime(template.closingTime());
        String categoryName = categoryNameById(merchant.getCategoryId());
        merchant.setCoverImage(merchantCoverImage(template.name(), template.coverImage(), categoryName));
        merchant.setImages(merchantImages(template.name(), template.coverImage(), categoryName, template.images()));
        merchant.setLatitude(template.latitude());
        merchant.setLongitude(template.longitude());
        if (merchant.getDescription() == null || merchant.getDescription().isBlank()) {
            merchant.setDescription(template.description());
        }
        merchantMapper.updateById(merchant);
    }

    private String categoryNameById(Long categoryId) {
        if (categoryId == null) {
            return "";
        }
        Category category = categoryMapper.selectById(categoryId);
        return category == null ? "" : category.getName();
    }

    private Long registerDemoUser(String username, String phone) {
        User existing = userMapper.selectOne(new LambdaQueryWrapper<User>()
                .and(w -> w.eq(User::getPhone, phone).or().eq(User::getUsername, username))
                .last("LIMIT 1"));
        if (existing != null) {
            return existing.getId();
        }
        RegisterDTO dto = new RegisterDTO();
        dto.setUsername(username);
        dto.setPhone(phone);
        dto.setPassword("123456");
        dto.setRole(1);
        return userService.register(dto).getId();
    }

    private String ownerUsername(String categoryName, int index) {
        return "demo_" + categoryCode(categoryName) + "_" + String.format("%02d", index);
    }

    private String demoPhone(Long categoryId, int index) {
        return "13" + String.format("%02d", categoryId % 100) + String.format("%07d", index * 37);
    }

    private void createDemoReviews(Long merchantId, Long userId, String categoryName, int index) {
        long existingCount = reviewMapper.selectCount(new LambdaQueryWrapper<Review>()
                .eq(Review::getMerchantId, merchantId));
        if (existingCount >= 3) {
            return;
        }
        List<String> contents = reviewContents(categoryName);
        for (int i = 0; i < Math.min(5, contents.size()); i++) {
            Review review = new Review();
            review.setMerchantId(merchantId);
            review.setUserId(userId);
            review.setRating(i == 3 && index % 4 == 0 ? 3 : 4 + ((index + i) % 2));
            review.setContent(contents.get((index + i) % contents.size()));
            reviewMapper.insert(review);
        }
    }

    private void createDemoPost(Long merchantId, Long userId, String categoryName, int index, String coverImage) {
        if (postMapper.selectCount(new LambdaQueryWrapper<Post>()
                .eq(Post::getMerchantId, merchantId)) > 0) {
            return;
        }
        Post post = new Post();
        post.setMerchantId(merchantId);
        post.setUserId(userId);
        post.setTitle(postTitle(categoryName, index));
        post.setContent(postContent(categoryName));
        post.setCoverImage(coverImage);
        post.setLikeCount(18 + index * 3);
        post.setViewCount(220 + index * 37);
        post.setStatus(1);
        postMapper.insert(post);
    }

    private void fixUnstablePostImages() {
        List<Post> posts = postMapper.selectList(new LambdaQueryWrapper<Post>());
        for (Post post : posts) {
            if (!needsStablePostCover(post.getCoverImage())
                    && !containsUnstableImage(post.getImages())) {
                continue;
            }
            Merchant merchant = post.getMerchantId() == null ? null : merchantMapper.selectById(post.getMerchantId());
            Category category = merchant == null || merchant.getCategoryId() == null
                    ? null
                    : categoryMapper.selectById(merchant.getCategoryId());
            String categoryName = category == null ? "" : category.getName();
            // 旧笔记里有不少远程图或分类图标。这里改成本地差异化封面，避免离线或外网慢时整屏同图。
            int seed = stableImageSeed(post.getId(), post.getMerchantId(), post.getTitle(), post.getContent());
            String cover = postFallbackCoverImage(categoryName, seed);
            post.setCoverImage(cover);
            post.setImages(images(cover,
                    postFallbackCoverImage(categoryName, seed + 1),
                    postFallbackCoverImage(categoryName, seed + 2)));
            postMapper.updateById(post);
        }
    }

    private boolean containsUnstableImage(String images) {
        return images != null && images.contains("https://images.unsplash.com/");
    }

    private boolean needsStablePostCover(String coverImage) {
        return coverImage == null
                || coverImage.isBlank()
                || coverImage.startsWith("https://images.unsplash.com/")
                || isLegacyPostCover(coverImage);
    }

    private boolean isLegacyPostCover(String coverImage) {
        if (coverImage == null) {
            return false;
        }
        return switch (coverImage) {
            case "/demo-covers/food.svg",
                 "/demo-covers/hotel.svg",
                 "/demo-covers/entertainment.svg",
                 "/demo-covers/shopping.svg",
                 "/demo-covers/life-service.svg",
                 "/demo-covers/fitness.svg",
                 "/demo-covers/education.svg",
                 "/demo-covers/health.svg" -> true;
            default -> false;
        };
    }

    private boolean isRemoteDemoCover(String coverImage) {
        return coverImage != null && coverImage.startsWith("https://images.unsplash.com/");
    }

    private void createDemoPackages(Long merchantId, String categoryName, int index) {
        for (PackageSeed seed : packageSeeds(categoryName, index)) {
            if (groupPackageMapper.selectCount(new LambdaQueryWrapper<GroupPackage>()
                    .eq(GroupPackage::getMerchantId, merchantId)
                    .eq(GroupPackage::getTitle, seed.title())) > 0) {
                continue;
            }
            GroupPackage groupPackage = new GroupPackage();
            groupPackage.setMerchantId(merchantId);
            groupPackage.setTitle(seed.title());
            groupPackage.setContent(seed.content());
            groupPackage.setOriginalPrice(seed.originalPrice());
            groupPackage.setSalePrice(seed.salePrice());
            groupPackage.setStock(40 + index * 3);
            groupPackage.setSoldCount(6 + index * 2);
            groupPackage.setStartTime(LocalDateTime.now().minusDays(3));
            groupPackage.setEndTime(LocalDateTime.now().plusDays(60 + index));
            groupPackage.setStatus(1);
            groupPackageMapper.insert(groupPackage);
        }
    }

    private void createDemoCoupons(Long merchantId, String categoryName, int index) {
        Coupon normal = createCouponIfAbsent(merchantId,
                couponTitle(categoryName, index),
                0,
                BigDecimal.valueOf(15 + (index % 4) * 5L),
                BigDecimal.valueOf(80 + (index % 3) * 40L),
                "到店消费可用，不与其他平台活动同享。");
        if (normal != null && index % 2 == 0) {
            Coupon seckill = createCouponIfAbsent(merchantId,
                    seckillCouponTitle(categoryName),
                    1,
                    BigDecimal.valueOf(39 + (index % 5) * 10L),
                    BigDecimal.ZERO,
                    "限时限量秒杀券，抢到后可在有效期内到店核销。");
            if (seckill != null) {
                createSeckillDetailIfAbsent(seckill, index);
            }
        }
    }

    private Coupon createCouponIfAbsent(Long merchantId, String title, int couponType,
                                        BigDecimal discountValue, BigDecimal threshold, String description) {
        Coupon existing = couponMapper.selectOne(new LambdaQueryWrapper<Coupon>()
                .eq(Coupon::getMerchantId, merchantId)
                .eq(Coupon::getTitle, title)
                .last("LIMIT 1"));
        if (existing != null) {
            return existing;
        }
        Coupon coupon = new Coupon();
        coupon.setMerchantId(merchantId);
        coupon.setTitle(title);
        coupon.setType(1);
        coupon.setCouponType(couponType);
        coupon.setDiscountValue(discountValue);
        coupon.setThreshold(threshold);
        coupon.setStartTime(LocalDateTime.now().minusDays(1));
        coupon.setEndTime(LocalDateTime.now().plusDays(45));
        coupon.setStatus(1);
        coupon.setDescription(description);
        couponMapper.insert(coupon);
        return coupon;
    }

    private void createSeckillDetailIfAbsent(Coupon coupon, int index) {
        if (coupon.getId() == null) {
            return;
        }
        if (seckillCouponMapper.selectCount(new LambdaQueryWrapper<SeckillCoupon>()
                .eq(SeckillCoupon::getCouponId, coupon.getId())) > 0) {
            return;
        }
        SeckillCoupon detail = new SeckillCoupon();
        detail.setCouponId(coupon.getId());
        detail.setSeckillPrice(BigDecimal.valueOf(9 + (index % 3) * 10L));
        detail.setTotalQty(30 + index);
        detail.setRemainingQty(30 + index);
        detail.setStartTime(LocalDateTime.now().minusHours(1));
        detail.setEndTime(LocalDateTime.now().plusDays(7));
        detail.setStatus(1);
        seckillCouponMapper.insert(detail);
    }

    private List<PackageSeed> packageSeeds(String categoryName, int index) {
        return switch (categoryName) {
            case "美食" -> List.of(
                    pkg("双人招牌套餐", "招牌主菜2份，小食2份，饮品2杯；周一至周日可用。", "168.00", price(98, index, 4)),
                    pkg("家庭分享套餐", "3-4人分享装，含热菜、小吃和饮品组合；建议提前预约。", "298.00", price(188, index, 6))
            );
            case "酒店" -> List.of(
                    pkg("舒适大床房1晚", "精选大床房住宿1晚，含双早；周末节假日需提前预约。", "688.00", price(388, index, 12)),
                    pkg("双人下午茶套餐", "双人下午茶，含甜点、饮品和休息区使用权益。", "268.00", price(158, index, 5))
            );
            case "休闲娱乐" -> List.of(
                    pkg("双人娱乐体验", "双人项目体验，含基础时段和饮品；到店核销使用。", "198.00", price(118, index, 4)),
                    pkg("四人畅玩套餐", "4人同行套餐，适合朋友聚会；高峰期建议预约。", "388.00", price(238, index, 7))
            );
            case "购物" -> List.of(
                    pkg("购物代金套餐", "实付抵扣门店消费，部分专柜和特价商品除外。", "300.00", price(248, index, 3)),
                    pkg("会员体验套餐", "含会员折扣、积分权益和指定商品体验。", "199.00", price(99, index, 4))
            );
            case "生活服务" -> List.of(
                    pkg("基础服务体验", "基础服务1次，含咨询、检测或护理项目。", "128.00", price(68, index, 3)),
                    pkg("精致护理套餐", "精选服务项目1次，含专业护理和基础用品。", "268.00", price(158, index, 5))
            );
            case "运动健身" -> List.of(
                    pkg("单次训练体验", "健身或团课体验1次，含基础体测和训练建议。", "99.00", price(39, index, 2)),
                    pkg("月卡体验套餐", "30天训练权益，含器械区和部分团课。", "399.00", price(199, index, 5))
            );
            case "教育培训" -> List.of(
                    pkg("试听体验课", "1对1或小班试听课1节，含学习规划建议。", "199.00", price(49, index, 3)),
                    pkg("能力测评套餐", "专业能力测评1次，含测评报告和课程建议。", "299.00", price(99, index, 4))
            );
            case "医疗健康" -> List.of(
                    pkg("基础健康检查", "基础检查1次，含报告解读；需提前预约。", "399.00", price(199, index, 6)),
                    pkg("安心护理套餐", "专项护理或检查服务1次，含专业建议。", "699.00", price(399, index, 8))
            );
            default -> List.of(
                    pkg("精选体验套餐", "门店精选服务1次，到店核销使用。", "168.00", price(88, index, 3)),
                    pkg("会员权益套餐", "含会员体验和指定服务权益。", "299.00", price(168, index, 5))
            );
        };
    }

    private List<String> reviewContents(String categoryName) {
        return switch (categoryName) {
            case "美食" -> List.of("海鲜很新鲜，出餐速度也快。", "环境舒服，适合朋友聚餐。", "服务挺细致，招牌菜味道稳定。", "人多的时候稍微要等位，但整体值得。", "性价比不错，下次还会来。");
            case "酒店" -> List.of("房间干净，床品舒服。", "位置方便，去商圈和地铁都不远。", "前台办理很快，服务态度好。", "早餐选择比预期丰富。", "隔音还可以，适合短途出行。");
            case "休闲娱乐" -> List.of("项目挺丰富，朋友聚会很合适。", "场地干净，工作人员引导清楚。", "套餐核销顺利，没有额外推销。", "高峰期人有点多，建议提前预约。", "整体体验轻松，周末来刚好。");
            case "购物" -> List.of("店员推荐比较专业，没有强推。", "商品陈列清楚，试用体验不错。", "活动价格合适，会员权益也清楚。", "位置好找，逛完附近还能吃饭。", "售后说明很细，买得比较放心。");
            case "生活服务" -> List.of("预约准时，服务流程清楚。", "师傅手法熟练，细节处理到位。", "店里环境整洁，体验比预期好。", "价格透明，没有临时加价。", "服务完成后还给了养护建议。");
            case "运动健身" -> List.of("器械维护不错，训练区不拥挤。", "教练讲解清楚，适合新手。", "团课氛围很好，强度刚刚好。", "更衣室干净，动线比较顺。", "体验课很实在，没有一直推卡。");
            case "教育培训" -> List.of("老师很耐心，课堂节奏不错。", "试听课后给了具体学习建议。", "环境安静，孩子反馈挺喜欢。", "课程内容比较系统，不是纯灌输。", "前台沟通清楚，排课也方便。");
            case "医疗健康" -> List.of("医生问诊细致，解释得很清楚。", "预约后等待时间不长。", "环境干净，流程比较规范。", "报告解读有耐心，建议也实用。", "护理人员态度温和，体验安心。");
            default -> List.of("服务体验不错，流程顺畅。", "环境干净，工作人员态度好。", "价格透明，核销也方便。", "整体符合预期。", "下次有需要还会考虑。");
        };
    }

    private String postTitle(String categoryName, int index) {
        return switch (categoryName) {
            case "美食" -> "这家店的招牌菜值得专门来一趟 " + index;
            case "酒店" -> "周末短住体验记录 " + index;
            case "休闲娱乐" -> "朋友聚会新去处 " + index;
            case "购物" -> "今天淘到一家好逛的店 " + index;
            case "生活服务" -> "一次省心的生活服务体验 " + index;
            case "运动健身" -> "体验课比想象中更友好 " + index;
            case "教育培训" -> "试听课后的真实感受 " + index;
            case "医疗健康" -> "一次比较安心的到店体验 " + index;
            default -> categoryName + "体验记录 " + index;
        };
    }

    private String postContent(String categoryName) {
        return switch (categoryName) {
            case "美食" -> "菜品出品稳定，环境也舒服，适合想轻松吃顿饭的时候来。";
            case "酒店" -> "位置、房间和服务都比较均衡，短途出行住起来省心。";
            case "休闲娱乐" -> "项目安排清楚，适合朋友一起消磨周末时间。";
            case "购物" -> "陈列和服务都在线，逛起来没有压力。";
            case "生活服务" -> "流程透明，服务细节到位，整体体验挺顺。";
            case "运动健身" -> "器械和课程都比较友好，新手也能跟上。";
            case "教育培训" -> "老师沟通耐心，试听后能看到比较清晰的学习建议。";
            case "医疗健康" -> "预约、问诊和说明都比较规范，体验安心。";
            default -> "这是一条更接近真实用户口吻的示例笔记，用来展示推荐和搜索效果。";
        };
    }

    private String couponTitle(String categoryName, int index) {
        BigDecimal discount = BigDecimal.valueOf(15 + (index % 4) * 5L);
        return switch (categoryName) {
            case "酒店" -> "住宿满减券 " + discount.stripTrailingZeros().toPlainString() + "元";
            case "运动健身" -> "训练体验抵扣券 " + discount.stripTrailingZeros().toPlainString() + "元";
            case "教育培训" -> "课程报名抵扣券 " + discount.stripTrailingZeros().toPlainString() + "元";
            case "医疗健康" -> "健康服务抵扣券 " + discount.stripTrailingZeros().toPlainString() + "元";
            default -> "到店消费满减券 " + discount.stripTrailingZeros().toPlainString() + "元";
        };
    }

    private String seckillCouponTitle(String categoryName) {
        return switch (categoryName) {
            case "美食" -> "限时秒杀招牌体验券";
            case "酒店" -> "限时秒杀下午茶券";
            case "休闲娱乐" -> "限时秒杀娱乐体验券";
            case "购物" -> "限时秒杀会员体验券";
            case "生活服务" -> "限时秒杀护理体验券";
            case "运动健身" -> "限时秒杀训练体验券";
            case "教育培训" -> "限时秒杀试听课券";
            case "医疗健康" -> "限时秒杀健康检查券";
            default -> "限时秒杀体验券";
        };
    }

    private PackageSeed pkg(String title, String content, String originalPrice, BigDecimal salePrice) {
        return new PackageSeed(title, content, new BigDecimal(originalPrice), salePrice);
    }

    private BigDecimal price(int base, int index, int step) {
        return BigDecimal.valueOf(base + (long) (index % 5) * step);
    }

    private String categoryCode(String categoryName) {
        return switch (categoryName) {
            case "美食" -> "food";
            case "酒店" -> "hotel";
            case "休闲娱乐" -> "entertainment";
            case "购物" -> "shopping";
            case "生活服务" -> "service";
            case "运动健身" -> "fitness";
            case "教育培训" -> "education";
            case "医疗健康" -> "health";
            default -> "merchant";
        };
    }

    private List<MerchantTemplate> merchantTemplates(String categoryName) {
        return switch (categoryName) {
            case "美食" -> List.of(
                    tpl("海风海鲜", "北京市朝阳区滨海路18号", "13810000001", "海鲜与家常菜结合的舒适小馆。", "09:00", "22:00", "https://images.unsplash.com/photo-1504674900247-0877df9cc836?auto=format&fit=crop&w=800&q=80", images("https://images.unsplash.com/photo-1504674900247-0877df9cc836?auto=format&fit=crop&w=800&q=80", "https://images.unsplash.com/photo-1559339352-11d035aa65de?auto=format&fit=crop&w=800&q=80", "https://images.unsplash.com/photo-1565299624946-b28f40a0ae38?auto=format&fit=crop&w=800&q=80"), "39.904200", "116.407400"),
                    tpl("拾味小馆", "朝阳北路66号", "13810000002", "适合朋友聚餐的热菜小馆。", "10:00", "21:30", "https://images.unsplash.com/photo-1414235077428-338989a2e8c0?auto=format&fit=crop&w=800&q=80", images("https://images.unsplash.com/photo-1414235077428-338989a2e8c0?auto=format&fit=crop&w=800&q=80", "https://images.unsplash.com/photo-1473093295043-cdd812d0e601?auto=format&fit=crop&w=800&q=80", "https://images.unsplash.com/photo-1498837167922-ddd27525d352?auto=format&fit=crop&w=800&q=80"), "39.905100", "116.408100"),
                    tpl("老街小炒", "东三环中路8号", "13810000003", "烟火气十足的本地小炒。", "10:30", "22:00", "https://images.unsplash.com/photo-1506084868230-bb9d95c24759?auto=format&fit=crop&w=800&q=80", images("https://images.unsplash.com/photo-1506084868230-bb9d95c24759?auto=format&fit=crop&w=800&q=80", "https://images.unsplash.com/photo-1473093295043-cdd812d0e601?auto=format&fit=crop&w=800&q=80", "https://images.unsplash.com/photo-1517248135467-4c7edcad34c4?auto=format&fit=crop&w=800&q=80"), "39.903800", "116.406900"),
                    tpl("云上烧肉", "建国门外大街12号", "13810000004", "主打烤肉和精致小食。", "11:00", "23:00", "https://images.unsplash.com/photo-1529193591184-b1d58069ecdd?auto=format&fit=crop&w=800&q=80", images("https://images.unsplash.com/photo-1529193591184-b1d58069ecdd?auto=format&fit=crop&w=800&q=80", "https://images.unsplash.com/photo-1544025162-d76694265947?auto=format&fit=crop&w=800&q=80", "https://images.unsplash.com/photo-1521305916504-4a1121188589?auto=format&fit=crop&w=800&q=80"), "39.904900", "116.409000"),
                    tpl("山城火锅", "工体北路20号", "13810000005", "麻辣锅底和现切牛肉是招牌。", "10:30", "23:30", "https://images.unsplash.com/photo-1552611052-33e04de081de?auto=format&fit=crop&w=800&q=80", images("https://images.unsplash.com/photo-1552611052-33e04de081de?auto=format&fit=crop&w=800&q=80", "https://images.unsplash.com/photo-1547592180-85f173990554?auto=format&fit=crop&w=800&q=80", "https://images.unsplash.com/photo-1458642849426-cfb7248ef6d5?auto=format&fit=crop&w=800&q=80"), "39.905400", "116.407900"),
                    tpl("半岛面馆", "阜成路28号", "13810000006", "汤面和拌面都很受欢迎。", "08:00", "21:00", "https://images.unsplash.com/photo-1569718212165-3a8278d5f624?auto=format&fit=crop&w=800&q=80", images("https://images.unsplash.com/photo-1569718212165-3a8278d5f624?auto=format&fit=crop&w=800&q=80", "https://images.unsplash.com/photo-1553621042-f6e147245754?auto=format&fit=crop&w=800&q=80", "https://images.unsplash.com/photo-1504674900247-0877df9cc836?auto=format&fit=crop&w=800&q=80"), "39.903200", "116.405800"),
                    tpl("谷香烘焙", "亮马桥路15号", "13810000007", "早午餐和现烤面包的好去处。", "08:30", "20:30", "https://images.unsplash.com/photo-1509440159590-4c6cb4f8f8f5?auto=format&fit=crop&w=800&q=80", images("https://images.unsplash.com/photo-1509440159590-4c6cb4f8f8f5?auto=format&fit=crop&w=800&q=80", "https://images.unsplash.com/photo-1549931319-a545dcf3bc73?auto=format&fit=crop&w=800&q=80", "https://images.unsplash.com/photo-1486427944299-d1955d23e34d?auto=format&fit=crop&w=800&q=80"), "39.904600", "116.408500"),
                    tpl("食光餐厅", "国贸西路9号", "13810000008", "适合约会的西式简餐。", "11:00", "22:00", "https://images.unsplash.com/photo-1529692236671-f1f6cf9683ba?auto=format&fit=crop&w=800&q=80", images("https://images.unsplash.com/photo-1529692236671-f1f6cf9683ba?auto=format&fit=crop&w=800&q=80", "https://images.unsplash.com/photo-1498579809087-ef1e558fd1da?auto=format&fit=crop&w=800&q=80", "https://images.unsplash.com/photo-1517248135467-4c7edcad34c4?auto=format&fit=crop&w=800&q=80"), "39.906000", "116.410100"),
                    tpl("暖汤居", "望京东路33号", "13810000009", "养生汤锅和砂锅菜。", "10:00", "22:00", "https://images.unsplash.com/photo-1517248135467-4c7edcad34c4?auto=format&fit=crop&w=800&q=80", images("https://images.unsplash.com/photo-1517248135467-4c7edcad34c4?auto=format&fit=crop&w=800&q=80", "https://images.unsplash.com/photo-1547592180-85f173990554?auto=format&fit=crop&w=800&q=80", "https://images.unsplash.com/photo-1526318896980-cf78c088247c?auto=format&fit=crop&w=800&q=80"), "39.907200", "116.409200"),
                    tpl("鲜味厨房", "三里屯路11号", "13810000010", "家常菜与特色小吃并重。", "09:30", "22:30", "https://images.unsplash.com/photo-1559339352-11d035aa65de?auto=format&fit=crop&w=800&q=80", images("https://images.unsplash.com/photo-1559339352-11d035aa65de?auto=format&fit=crop&w=800&q=80", "https://images.unsplash.com/photo-1517248135467-4c7edcad34c4?auto=format&fit=crop&w=800&q=80", "https://images.unsplash.com/photo-1504674900247-0877df9cc836?auto=format&fit=crop&w=800&q=80"), "39.904700", "116.407100"),
                    tpl("邻里饭堂", "酒仙桥路26号", "13810000011", "价格亲民的社区餐厅。", "09:00", "21:00", "https://images.unsplash.com/photo-1504674900247-0877df9cc836?auto=format&fit=crop&w=800&q=80", images("https://images.unsplash.com/photo-1504674900247-0877df9cc836?auto=format&fit=crop&w=800&q=80", "https://images.unsplash.com/photo-1498837167922-ddd27525d352?auto=format&fit=crop&w=800&q=80", "https://images.unsplash.com/photo-1473093295043-cdd812d0e601?auto=format&fit=crop&w=800&q=80"), "39.903900", "116.404900"),
                    tpl("花间餐吧", "双井路48号", "13810000012", "融合轻食、咖啡和夜宵。", "10:00", "23:00", "https://images.unsplash.com/photo-1444234158337-7b66f5d8b8c0?auto=format&fit=crop&w=800&q=80", images("https://images.unsplash.com/photo-1444234158337-7b66f5d8b8c0?auto=format&fit=crop&w=800&q=80", "https://images.unsplash.com/photo-1504674900247-0877df9cc836?auto=format&fit=crop&w=800&q=80", "https://images.unsplash.com/photo-1521305916504-4a1121188589?auto=format&fit=crop&w=800&q=80"), "39.905800", "116.406300"),
                    tpl("漫味私厨", "望京东园四区9号", "13810000013", "主打家庭式私房菜和时令食材。", "11:00", "22:00", "https://images.unsplash.com/photo-1490645935967-10de6ba17061?auto=format&fit=crop&w=800&q=80", images("https://images.unsplash.com/photo-1490645935967-10de6ba17061?auto=format&fit=crop&w=800&q=80", "https://images.unsplash.com/photo-1547592180-85f173990554?auto=format&fit=crop&w=800&q=80", "https://images.unsplash.com/photo-1559339352-11d035aa65de?auto=format&fit=crop&w=800&q=80"), "39.906300", "116.408800"),
                    tpl("北岸小馆", "望京西路27号", "13810000014", "清淡家常与特色小炒兼顾。", "09:30", "21:30", "https://images.unsplash.com/photo-1517248135467-4c7edcad34c4?auto=format&fit=crop&w=800&q=80", images("https://images.unsplash.com/photo-1517248135467-4c7edcad34c4?auto=format&fit=crop&w=800&q=80", "https://images.unsplash.com/photo-1498837167922-ddd27525d352?auto=format&fit=crop&w=800&q=80", "https://images.unsplash.com/photo-1473093295043-cdd812d0e601?auto=format&fit=crop&w=800&q=80"), "39.906800", "116.405900"),
                    tpl("禾田食堂", "三里屯南路6号", "13810000015", "温馨食堂风，适合日常就餐。", "10:00", "21:00", "https://images.unsplash.com/photo-1504674900247-0877df9cc836?auto=format&fit=crop&w=800&q=80", images("https://images.unsplash.com/photo-1504674900247-0877df9cc836?auto=format&fit=crop&w=800&q=80", "https://images.unsplash.com/photo-1565299624946-b28f40a0ae38?auto=format&fit=crop&w=800&q=80", "https://images.unsplash.com/photo-1473093295043-cdd812d0e601?auto=format&fit=crop&w=800&q=80"), "39.904300", "116.409500")
            );
            case "酒店" -> List.of(
                    tpl("云栖酒店", "世纪大道88号", "13820000001", "适合商务和短途出行。", "08:00", "23:30", "https://images.unsplash.com/photo-1566073771259-6a8506099945?auto=format&fit=crop&w=800&q=80", images("https://images.unsplash.com/photo-1566073771259-6a8506099945?auto=format&fit=crop&w=800&q=80", "https://images.unsplash.com/photo-1445019980597-93fa8acb246c?auto=format&fit=crop&w=800&q=80", "https://images.unsplash.com/photo-1494526585095-c41746248156?auto=format&fit=crop&w=800&q=80"), "31.230400", "121.473700"),
                    tpl("星河酒店", "陆家嘴环路16号", "13820000002", "高层景观和简洁客房。", "08:00", "23:00", "https://images.unsplash.com/photo-1445019980597-93fa8acb246c?auto=format&fit=crop&w=800&q=80", images("https://images.unsplash.com/photo-1445019980597-93fa8acb246c?auto=format&fit=crop&w=800&q=80", "https://images.unsplash.com/photo-1501117716987-c8e1ecb210b8?auto=format&fit=crop&w=800&q=80", "https://images.unsplash.com/photo-1505693416388-ac5ce068fe85?auto=format&fit=crop&w=800&q=80"), "31.231100", "121.474100"),
                    tpl("澜庭酒店", "人民广场西侧6号", "13820000003", "位置便利，适合家庭入住。", "07:30", "23:00", "https://images.unsplash.com/photo-1494526585095-c41746248156?auto=format&fit=crop&w=800&q=80", images("https://images.unsplash.com/photo-1494526585095-c41746248156?auto=format&fit=crop&w=800&q=80", "https://images.unsplash.com/photo-1590490360182-c33d57733427?auto=format&fit=crop&w=800&q=80", "https://images.unsplash.com/photo-1571896349842-33c89424de2d?auto=format&fit=crop&w=800&q=80"), "31.229800", "121.472900"),
                    tpl("锦岸酒店", "徐家汇路22号", "13820000004", "配套齐全的中高端酒店。", "08:00", "23:30", "https://images.unsplash.com/photo-1505693416388-ac5ce068fe85?auto=format&fit=crop&w=800&q=80", images("https://images.unsplash.com/photo-1505693416388-ac5ce068fe85?auto=format&fit=crop&w=800&q=80", "https://images.unsplash.com/photo-1505693416388-ac5ce068fe85?auto=format&fit=crop&w=800&q=80", "https://images.unsplash.com/photo-1505693416388-ac5ce068fe85?auto=format&fit=crop&w=800&q=80"), "31.230900", "121.475000"),
                    tpl("栖悦酒店", "南京东路18号", "13820000005", "适合逛街住宿的精品酒店。", "08:00", "23:00", "https://images.unsplash.com/photo-1571896349842-33c89424de2d?auto=format&fit=crop&w=800&q=80", images("https://images.unsplash.com/photo-1571896349842-33c89424de2d?auto=format&fit=crop&w=800&q=80", "https://images.unsplash.com/photo-1590490360182-c33d57733427?auto=format&fit=crop&w=800&q=80", "https://images.unsplash.com/photo-1505693416388-ac5ce068fe85?auto=format&fit=crop&w=800&q=80"), "31.231500", "121.473200"),
                    tpl("尚雅酒店", "浦东南路45号", "13820000006", "安静舒适的商务酒店。", "07:30", "22:30", "https://images.unsplash.com/photo-1444201983204-c43cbd584d93?auto=format&fit=crop&w=800&q=80", images("https://images.unsplash.com/photo-1444201983204-c43cbd584d93?auto=format&fit=crop&w=800&q=80", "https://images.unsplash.com/photo-1501117716987-c8e1ecb210b8?auto=format&fit=crop&w=800&q=80", "https://images.unsplash.com/photo-1494526585095-c41746248156?auto=format&fit=crop&w=800&q=80"), "31.229900", "121.472100"),
                    tpl("和风酒店", "武宁路12号", "13820000007", "适合周末小住。", "08:00", "22:00", "https://images.unsplash.com/photo-1494526585095-c41746248156?auto=format&fit=crop&w=800&q=80", images("https://images.unsplash.com/photo-1494526585095-c41746248156?auto=format&fit=crop&w=800&q=80", "https://images.unsplash.com/photo-1444201983204-c43cbd584d93?auto=format&fit=crop&w=800&q=80", "https://images.unsplash.com/photo-1445019980597-93fa8acb246c?auto=format&fit=crop&w=800&q=80"), "31.232000", "121.474800"),
                    tpl("云澜客栈", "静安寺路30号", "13820000008", "轻松惬意的城市客栈。", "08:00", "22:00", "https://images.unsplash.com/photo-1505693416388-ac5ce068fe85?auto=format&fit=crop&w=800&q=80", images("https://images.unsplash.com/photo-1505693416388-ac5ce068fe85?auto=format&fit=crop&w=800&q=80", "https://images.unsplash.com/photo-1590490360182-c33d57733427?auto=format&fit=crop&w=800&q=80", "https://images.unsplash.com/photo-1501117716987-c8e1ecb210b8?auto=format&fit=crop&w=800&q=80"), "31.230100", "121.471900"),
                    tpl("逸境酒店", "淮海中路66号", "13820000009", "简约设计风住宿。", "08:00", "23:00", "https://images.unsplash.com/photo-1590490360182-c33d57733427?auto=format&fit=crop&w=800&q=80", images("https://images.unsplash.com/photo-1590490360182-c33d57733427?auto=format&fit=crop&w=800&q=80", "https://images.unsplash.com/photo-1571896349842-33c89424de2d?auto=format&fit=crop&w=800&q=80", "https://images.unsplash.com/photo-1445019980597-93fa8acb246c?auto=format&fit=crop&w=800&q=80"), "31.230700", "121.475300"),
                    tpl("泊岸酒店", "长寿路51号", "13820000010", "适合差旅和短住。", "07:30", "22:30", "https://images.unsplash.com/photo-1501117716987-c8e1ecb210b8?auto=format&fit=crop&w=800&q=80", images("https://images.unsplash.com/photo-1501117716987-c8e1ecb210b8?auto=format&fit=crop&w=800&q=80", "https://images.unsplash.com/photo-1505693416388-ac5ce068fe85?auto=format&fit=crop&w=800&q=80", "https://images.unsplash.com/photo-1494526585095-c41746248156?auto=format&fit=crop&w=800&q=80"), "31.229300", "121.474500"),
                    tpl("悦庭酒店", "中山南路75号", "13820000011", "房型丰富，服务细致。", "08:00", "23:30", "https://images.unsplash.com/photo-1444201983204-c43cbd584d93?auto=format&fit=crop&w=800&q=80", images("https://images.unsplash.com/photo-1444201983204-c43cbd584d93?auto=format&fit=crop&w=800&q=80", "https://images.unsplash.com/photo-1571896349842-33c89424de2d?auto=format&fit=crop&w=800&q=80", "https://images.unsplash.com/photo-1590490360182-c33d57733427?auto=format&fit=crop&w=800&q=80"), "31.231800", "121.472500"),
                    tpl("安舍酒店", "康定路40号", "13820000012", "温馨安静的休憩空间。", "08:00", "22:30", "https://images.unsplash.com/photo-1505693416388-ac5ce068fe85?auto=format&fit=crop&w=800&q=80", images("https://images.unsplash.com/photo-1505693416388-ac5ce068fe85?auto=format&fit=crop&w=800&q=80", "https://images.unsplash.com/photo-1445019980597-93fa8acb246c?auto=format&fit=crop&w=800&q=80", "https://images.unsplash.com/photo-1501117716987-c8e1ecb210b8?auto=format&fit=crop&w=800&q=80"), "31.230000", "121.474900"),
                    tpl("澜湾酒店", "南京东路88号", "13820000013", "临近商圈的轻奢住宿体验。", "08:00", "23:00", "https://images.unsplash.com/photo-1505693416388-ac5ce068fe85?auto=format&fit=crop&w=800&q=80", images("https://images.unsplash.com/photo-1505693416388-ac5ce068fe85?auto=format&fit=crop&w=800&q=80", "https://images.unsplash.com/photo-1571896349842-33c89424de2d?auto=format&fit=crop&w=800&q=80", "https://images.unsplash.com/photo-1590490360182-c33d57733427?auto=format&fit=crop&w=800&q=80"), "31.232200", "121.475600"),
                    tpl("栖岸公寓酒店", "陆家嘴环路38号", "13820000014", "适合长住和商务差旅。", "07:30", "23:30", "https://images.unsplash.com/photo-1445019980597-93fa8acb246c?auto=format&fit=crop&w=800&q=80", images("https://images.unsplash.com/photo-1445019980597-93fa8acb246c?auto=format&fit=crop&w=800&q=80", "https://images.unsplash.com/photo-1494526585095-c41746248156?auto=format&fit=crop&w=800&q=80", "https://images.unsplash.com/photo-1501117716987-c8e1ecb210b8?auto=format&fit=crop&w=800&q=80"), "31.233100", "121.474200"),
                    tpl("悦邻酒店", "静安寺路68号", "13820000015", "步行友好型精品酒店。", "08:00", "22:30", "https://images.unsplash.com/photo-1571896349842-33c89424de2d?auto=format&fit=crop&w=800&q=80", images("https://images.unsplash.com/photo-1571896349842-33c89424de2d?auto=format&fit=crop&w=800&q=80", "https://images.unsplash.com/photo-1505693416388-ac5ce068fe85?auto=format&fit=crop&w=800&q=80", "https://images.unsplash.com/photo-1494526585095-c41746248156?auto=format&fit=crop&w=800&q=80"), "31.230800", "121.473900")
            );
            case "休闲娱乐" -> List.of(
                    tpl("星途KTV", "深南大道18号", "13830000001", "包厢多，适合聚会唱歌。", "12:00", "02:00", "https://images.unsplash.com/photo-1516280440614-37939bbacd81?auto=format&fit=crop&w=800&q=80", images("https://images.unsplash.com/photo-1516280440614-37939bbacd81?auto=format&fit=crop&w=800&q=80", "https://images.unsplash.com/photo-1501386761578-eac5c94b800a?auto=format&fit=crop&w=800&q=80", "https://images.unsplash.com/photo-1487180144351-b8472da7d491?auto=format&fit=crop&w=800&q=80"), "22.543100", "114.057900"),
                    tpl("云端影城", "华强北路33号", "13830000002", "影院排片丰富，环境舒适。", "10:00", "23:30", "https://images.unsplash.com/photo-1489599849927-2ee91cede3ba?auto=format&fit=crop&w=800&q=80", images("https://images.unsplash.com/photo-1489599849927-2ee91cede3ba?auto=format&fit=crop&w=800&q=80", "https://images.unsplash.com/photo-1517604931442-7e0c8ed2963c?auto=format&fit=crop&w=800&q=80", "https://images.unsplash.com/photo-1460726136025-9f2d60d78f54?auto=format&fit=crop&w=800&q=80"), "22.543900", "114.058500"),
                    tpl("潮玩桌游社", "南山大道10号", "13830000003", "桌游和轻社交空间。", "13:00", "23:00", "https://images.unsplash.com/photo-1511512578047-dfb367046420?auto=format&fit=crop&w=800&q=80", images("https://images.unsplash.com/photo-1511512578047-dfb367046420?auto=format&fit=crop&w=800&q=80", "https://images.unsplash.com/photo-1493711662062-fa541adb3fc8?auto=format&fit=crop&w=800&q=80", "https://images.unsplash.com/photo-1514516870926-2059891d2a81?auto=format&fit=crop&w=800&q=80"), "22.542400", "114.056800"),
                    tpl("乐动保龄球馆", "科技园路28号", "13830000004", "适合朋友组局。", "10:00", "22:30", "https://images.unsplash.com/photo-1461896836934-ffe607ba8211?auto=format&fit=crop&w=800&q=80", images("https://images.unsplash.com/photo-1461896836934-ffe607ba8211?auto=format&fit=crop&w=800&q=80", "https://images.unsplash.com/photo-1501386761578-eac5c94b800a?auto=format&fit=crop&w=800&q=80", "https://images.unsplash.com/photo-1517604931442-7e0c8ed2963c?auto=format&fit=crop&w=800&q=80"), "22.544200", "114.059000"),
                    tpl("午后剧场", "海岸城北街5号", "13830000005", "小剧场与演出空间。", "11:00", "22:00", "https://images.unsplash.com/photo-1501386761578-eac5c94b800a?auto=format&fit=crop&w=800&q=80", images("https://images.unsplash.com/photo-1501386761578-eac5c94b800a?auto=format&fit=crop&w=800&q=80", "https://images.unsplash.com/photo-1516280440614-37939bbacd81?auto=format&fit=crop&w=800&q=80", "https://images.unsplash.com/photo-1489599849927-2ee91cede3ba?auto=format&fit=crop&w=800&q=80"), "22.543600", "114.057200"),
                    tpl("拾光书吧", "科苑路42号", "13830000006", "书吧、咖啡和小型沙龙。", "09:00", "22:00", "https://images.unsplash.com/photo-1495446815901-a7297e633e8d?auto=format&fit=crop&w=800&q=80", images("https://images.unsplash.com/photo-1495446815901-a7297e633e8d?auto=format&fit=crop&w=800&q=80", "https://images.unsplash.com/photo-1517604931442-7e0c8ed2963c?auto=format&fit=crop&w=800&q=80", "https://images.unsplash.com/photo-1487180144351-b8472da7d491?auto=format&fit=crop&w=800&q=80"), "22.542900", "114.058900"),
                    tpl("幻境密室", "深南大道52号", "13830000007", "沉浸式主题密室体验。", "13:00", "23:30", "https://images.unsplash.com/photo-1529634890131-4f1b8f7a0d0f?auto=format&fit=crop&w=800&q=80", images("https://images.unsplash.com/photo-1529634890131-4f1b8f7a0d0f?auto=format&fit=crop&w=800&q=80", "https://images.unsplash.com/photo-1511512578047-dfb367046420?auto=format&fit=crop&w=800&q=80", "https://images.unsplash.com/photo-1460726136025-9f2d60d78f54?auto=format&fit=crop&w=800&q=80"), "22.544700", "114.056900"),
                    tpl("慢游剧本杀", "南海大道19号", "13830000008", "适合多人组局推理。", "13:00", "23:30", "https://images.unsplash.com/photo-1511512578047-dfb367046420?auto=format&fit=crop&w=800&q=80", images("https://images.unsplash.com/photo-1511512578047-dfb367046420?auto=format&fit=crop&w=800&q=80", "https://images.unsplash.com/photo-1493711662062-fa541adb3fc8?auto=format&fit=crop&w=800&q=80", "https://images.unsplash.com/photo-1514516870926-2059891d2a81?auto=format&fit=crop&w=800&q=80"), "22.543300", "114.059200"),
                    tpl("星河Livehouse", "后海大道9号", "13830000009", "演出和酒水搭配的夜生活空间。", "18:00", "03:00", "https://images.unsplash.com/photo-1501386761578-eac5c94b800a?auto=format&fit=crop&w=800&q=80", images("https://images.unsplash.com/photo-1501386761578-eac5c94b800a?auto=format&fit=crop&w=800&q=80", "https://images.unsplash.com/photo-1516280440614-37939bbacd81?auto=format&fit=crop&w=800&q=80", "https://images.unsplash.com/photo-1489599849927-2ee91cede3ba?auto=format&fit=crop&w=800&q=80"), "22.544100", "114.057100"),
                    tpl("泡泡温泉馆", "侨城东路21号", "13830000010", "放松休闲与轻养生。", "10:00", "23:00", "https://images.unsplash.com/photo-1544161515-4ab6ce6db874?auto=format&fit=crop&w=800&q=80", images("https://images.unsplash.com/photo-1544161515-4ab6ce6db874?auto=format&fit=crop&w=800&q=80", "https://images.unsplash.com/photo-1489599849927-2ee91cede3ba?auto=format&fit=crop&w=800&q=80", "https://images.unsplash.com/photo-1460726136025-9f2d60d78f54?auto=format&fit=crop&w=800&q=80"), "22.542700", "114.058300"),
                    tpl("悦动台球会所", "滨海大道30号", "13830000011", "台球、休息区和简餐。", "12:00", "02:00", "https://images.unsplash.com/photo-1494438639946-1ebd1d20bf85?auto=format&fit=crop&w=800&q=80", images("https://images.unsplash.com/photo-1494438639946-1ebd1d20bf85?auto=format&fit=crop&w=800&q=80", "https://images.unsplash.com/photo-1517604931442-7e0c8ed2963c?auto=format&fit=crop&w=800&q=80", "https://images.unsplash.com/photo-1514516870926-2059891d2a81?auto=format&fit=crop&w=800&q=80"), "22.543500", "114.056500"),
                    tpl("森语茶社", "白石路11号", "13830000012", "安静聊天和下午茶。", "10:00", "22:00", "https://images.unsplash.com/photo-1495474472287-4d71bcdd2085?auto=format&fit=crop&w=800&q=80", images("https://images.unsplash.com/photo-1495474472287-4d71bcdd2085?auto=format&fit=crop&w=800&q=80", "https://images.unsplash.com/photo-1493711662062-fa541adb3fc8?auto=format&fit=crop&w=800&q=80", "https://images.unsplash.com/photo-1487180144351-b8472da7d491?auto=format&fit=crop&w=800&q=80"), "22.544000", "114.058000"),
                    tpl("湾畔影咖", "海岸城南街12号", "13830000013", "电影放映与咖啡简餐结合。", "11:00", "00:30", "https://images.unsplash.com/photo-1489599849927-2ee91cede3ba?auto=format&fit=crop&w=800&q=80", images("https://images.unsplash.com/photo-1489599849927-2ee91cede3ba?auto=format&fit=crop&w=800&q=80", "https://images.unsplash.com/photo-1517604931442-7e0c8ed2963c?auto=format&fit=crop&w=800&q=80", "https://images.unsplash.com/photo-1460726136025-9f2d60d78f54?auto=format&fit=crop&w=800&q=80"), "22.544600", "114.059300"),
                    tpl("夜色书屋", "科技园南区18号", "13830000014", "带轻食的安静阅读空间。", "09:00", "23:30", "https://images.unsplash.com/photo-1495446815901-a7297e633e8d?auto=format&fit=crop&w=800&q=80", images("https://images.unsplash.com/photo-1495446815901-a7297e633e8d?auto=format&fit=crop&w=800&q=80", "https://images.unsplash.com/photo-1493711662062-fa541adb3fc8?auto=format&fit=crop&w=800&q=80", "https://images.unsplash.com/photo-1511512578047-dfb367046420?auto=format&fit=crop&w=800&q=80"), "22.542900", "114.057500"),
                    tpl("灯塔剧场", "后海大道28号", "13830000015", "小剧场和现场演出空间。", "13:00", "23:30", "https://images.unsplash.com/photo-1501386761578-eac5c94b800a?auto=format&fit=crop&w=800&q=80", images("https://images.unsplash.com/photo-1501386761578-eac5c94b800a?auto=format&fit=crop&w=800&q=80", "https://images.unsplash.com/photo-1516280440614-37939bbacd81?auto=format&fit=crop&w=800&q=80", "https://images.unsplash.com/photo-1489599849927-2ee91cede3ba?auto=format&fit=crop&w=800&q=80"), "22.545200", "114.056900")
            );
            case "购物" -> List.of(
                    tpl("星选生活馆", "天河路88号", "13840000001", "日用百货和小家电集合店。", "09:30", "22:30", "https://images.unsplash.com/photo-1555529669-e69e7aa0ba9b?auto=format&fit=crop&w=800&q=80", images("https://images.unsplash.com/photo-1555529669-e69e7aa0ba9b?auto=format&fit=crop&w=800&q=80", "https://images.unsplash.com/photo-1524758631624-e2822e304c36?auto=format&fit=crop&w=800&q=80", "https://images.unsplash.com/photo-1483985988355-763728e1935b?auto=format&fit=crop&w=800&q=80"), "23.129100", "113.264400"),
                    tpl("优物百货", "体育西路12号", "13840000002", "适合一站式采购。", "09:00", "22:00", "https://images.unsplash.com/photo-1483985988355-763728e1935b?auto=format&fit=crop&w=800&q=80", images("https://images.unsplash.com/photo-1483985988355-763728e1935b?auto=format&fit=crop&w=800&q=80", "https://images.unsplash.com/photo-1555529669-e69e7aa0ba9b?auto=format&fit=crop&w=800&q=80", "https://images.unsplash.com/photo-1524758631624-e2822e304c36?auto=format&fit=crop&w=800&q=80"), "23.129700", "113.265000"),
                    tpl("橙市精选", "珠江新城路21号", "13840000003", "精选家居和礼品。", "10:00", "22:30", "https://images.unsplash.com/photo-1524758631624-e2822e304c36?auto=format&fit=crop&w=800&q=80", images("https://images.unsplash.com/photo-1524758631624-e2822e304c36?auto=format&fit=crop&w=800&q=80", "https://images.unsplash.com/photo-1483985988355-763728e1935b?auto=format&fit=crop&w=800&q=80", "https://images.unsplash.com/photo-1555529669-e69e7aa0ba9b?auto=format&fit=crop&w=800&q=80"), "23.128500", "113.263600"),
                    tpl("云尚集合店", "中山五路30号", "13840000004", "潮流商品和生活杂货。", "09:30", "22:00", "https://images.unsplash.com/photo-1505740420928-5e560c06d30e?auto=format&fit=crop&w=800&q=80", images("https://images.unsplash.com/photo-1505740420928-5e560c06d30e?auto=format&fit=crop&w=800&q=80", "https://images.unsplash.com/photo-1483985988355-763728e1935b?auto=format&fit=crop&w=800&q=80", "https://images.unsplash.com/photo-1555529669-e69e7aa0ba9b?auto=format&fit=crop&w=800&q=80"), "23.130000", "113.264900"),
                    tpl("悦购优选", "北京路46号", "13840000005", "年轻人喜欢的精选商店。", "10:00", "22:30", "https://images.unsplash.com/photo-1512436991641-6745cdb1723f?auto=format&fit=crop&w=800&q=80", images("https://images.unsplash.com/photo-1512436991641-6745cdb1723f?auto=format&fit=crop&w=800&q=80", "https://images.unsplash.com/photo-1524758631624-e2822e304c36?auto=format&fit=crop&w=800&q=80", "https://images.unsplash.com/photo-1555529669-e69e7aa0ba9b?auto=format&fit=crop&w=800&q=80"), "23.129500", "113.265200"),
                    tpl("好物工坊", "江南西路17号", "13840000006", "家居与文创结合。", "09:00", "21:30", "https://images.unsplash.com/photo-1513694203232-719a280e022f?auto=format&fit=crop&w=800&q=80", images("https://images.unsplash.com/photo-1513694203232-719a280e022f?auto=format&fit=crop&w=800&q=80", "https://images.unsplash.com/photo-1512436991641-6745cdb1723f?auto=format&fit=crop&w=800&q=80", "https://images.unsplash.com/photo-1524758631624-e2822e304c36?auto=format&fit=crop&w=800&q=80"), "23.128900", "113.262900"),
                    tpl("百汇便利", "淘金路8号", "13840000007", "补货和应急购物方便。", "08:00", "23:00", "https://images.unsplash.com/photo-1542838132-92c53300491e?auto=format&fit=crop&w=800&q=80", images("https://images.unsplash.com/photo-1542838132-92c53300491e?auto=format&fit=crop&w=800&q=80", "https://images.unsplash.com/photo-1483985988355-763728e1935b?auto=format&fit=crop&w=800&q=80", "https://images.unsplash.com/photo-1512436991641-6745cdb1723f?auto=format&fit=crop&w=800&q=80"), "23.130400", "113.263900"),
                    tpl("新潮集市", "体育东路26号", "13840000008", "潮流服饰和配饰。", "10:00", "22:00", "https://images.unsplash.com/photo-1441984904996-e0b6ba687e04?auto=format&fit=crop&w=800&q=80", images("https://images.unsplash.com/photo-1441984904996-e0b6ba687e04?auto=format&fit=crop&w=800&q=80", "https://images.unsplash.com/photo-1512436991641-6745cdb1723f?auto=format&fit=crop&w=800&q=80", "https://images.unsplash.com/photo-1524758631624-e2822e304c36?auto=format&fit=crop&w=800&q=80"), "23.129900", "113.266000"),
                    tpl("臻选超市", "花城大道55号", "13840000009", "生鲜和日用品齐全。", "08:30", "22:30", "https://images.unsplash.com/photo-1542838132-92c53300491e?auto=format&fit=crop&w=800&q=80", images("https://images.unsplash.com/photo-1542838132-92c53300491e?auto=format&fit=crop&w=800&q=80", "https://images.unsplash.com/photo-1524758631624-e2822e304c36?auto=format&fit=crop&w=800&q=80", "https://images.unsplash.com/photo-1483985988355-763728e1935b?auto=format&fit=crop&w=800&q=80"), "23.128700", "113.264800"),
                    tpl("美好杂货铺", "岗顶路13号", "13840000010", "温暖的小店氛围。", "09:00", "21:00", "https://images.unsplash.com/photo-1512436991641-6745cdb1723f?auto=format&fit=crop&w=800&q=80", images("https://images.unsplash.com/photo-1512436991641-6745cdb1723f?auto=format&fit=crop&w=800&q=80", "https://images.unsplash.com/photo-1513694203232-719a280e022f?auto=format&fit=crop&w=800&q=80", "https://images.unsplash.com/photo-1505740420928-5e560c06d30e?auto=format&fit=crop&w=800&q=80"), "23.129300", "113.262700"),
                    tpl("云朵选物", "杨箕路20号", "13840000011", "轻生活杂货和礼物。", "10:00", "22:00", "https://images.unsplash.com/photo-1512436991641-6745cdb1723f?auto=format&fit=crop&w=800&q=80", images("https://images.unsplash.com/photo-1512436991641-6745cdb1723f?auto=format&fit=crop&w=800&q=80", "https://images.unsplash.com/photo-1524758631624-e2822e304c36?auto=format&fit=crop&w=800&q=80", "https://images.unsplash.com/photo-1513694203232-719a280e022f?auto=format&fit=crop&w=800&q=80"), "23.130200", "113.265500"),
                    tpl("拾趣商店", "猎德路9号", "13840000012", "兼具实用和趣味。", "09:30", "22:00", "https://images.unsplash.com/photo-1524758631624-e2822e304c36?auto=format&fit=crop&w=800&q=80", images("https://images.unsplash.com/photo-1524758631624-e2822e304c36?auto=format&fit=crop&w=800&q=80", "https://images.unsplash.com/photo-1512436991641-6745cdb1723f?auto=format&fit=crop&w=800&q=80", "https://images.unsplash.com/photo-1505740420928-5e560c06d30e?auto=format&fit=crop&w=800&q=80"), "23.129800", "113.263300"),
                    tpl("云采买手店", "珠江新城花城大道36号", "13840000013", "精选日常好物和礼品。", "10:00", "22:30", "https://images.unsplash.com/photo-1505740420928-5e560c06d30e?auto=format&fit=crop&w=800&q=80", images("https://images.unsplash.com/photo-1505740420928-5e560c06d30e?auto=format&fit=crop&w=800&q=80", "https://images.unsplash.com/photo-1512436991641-6745cdb1723f?auto=format&fit=crop&w=800&q=80", "https://images.unsplash.com/photo-1524758631624-e2822e304c36?auto=format&fit=crop&w=800&q=80"), "23.130100", "113.264700"),
                    tpl("橘子便利站", "体育西横路17号", "13840000014", "补货、代取和即时采购。", "08:00", "23:30", "https://images.unsplash.com/photo-1542838132-92c53300491e?auto=format&fit=crop&w=800&q=80", images("https://images.unsplash.com/photo-1542838132-92c53300491e?auto=format&fit=crop&w=800&q=80", "https://images.unsplash.com/photo-1483985988355-763728e1935b?auto=format&fit=crop&w=800&q=80", "https://images.unsplash.com/photo-1555529669-e69e7aa0ba9b?auto=format&fit=crop&w=800&q=80"), "23.129600", "113.265400"),
                    tpl("拾光文创店", "广州塔南路8号", "13840000015", "文创礼品和生活周边。", "10:00", "22:00", "https://images.unsplash.com/photo-1513694203232-719a280e022f?auto=format&fit=crop&w=800&q=80", images("https://images.unsplash.com/photo-1513694203232-719a280e022f?auto=format&fit=crop&w=800&q=80", "https://images.unsplash.com/photo-1512436991641-6745cdb1723f?auto=format&fit=crop&w=800&q=80", "https://images.unsplash.com/photo-1505740420928-5e560c06d30e?auto=format&fit=crop&w=800&q=80"), "23.128900", "113.263100")
            );
            case "生活服务" -> List.of(
                    tpl("洁净洗护", "武侯大道18号", "13850000001", "衣物洗护和精洗服务。", "08:30", "22:00", "https://images.unsplash.com/photo-1541614087130-c1c5b7b6ee42?auto=format&fit=crop&w=800&q=80", images("https://images.unsplash.com/photo-1541614087130-c1c5b7b6ee42?auto=format&fit=crop&w=800&q=80", "https://images.unsplash.com/photo-1527515862127-a4fc05baf7a5?auto=format&fit=crop&w=800&q=80", "https://images.unsplash.com/photo-1519741497674-611481863552?auto=format&fit=crop&w=800&q=80"), "30.572800", "104.066800"),
                    tpl("安心家政", "高升桥路6号", "13850000002", "上门保洁和收纳整理。", "08:00", "20:00", "https://images.unsplash.com/photo-1527515862127-a4fc05baf7a5?auto=format&fit=crop&w=800&q=80", images("https://images.unsplash.com/photo-1527515862127-a4fc05baf7a5?auto=format&fit=crop&w=800&q=80", "https://images.unsplash.com/photo-1541614087130-c1c5b7b6ee42?auto=format&fit=crop&w=800&q=80", "https://images.unsplash.com/photo-1519741497674-611481863552?auto=format&fit=crop&w=800&q=80"), "30.573500", "104.067500"),
                    tpl("便民维修站", "科华北路31号", "13850000003", "家电和小修快修。", "09:00", "21:00", "https://images.unsplash.com/photo-1497366754035-f200968a6e72?auto=format&fit=crop&w=800&q=80", images("https://images.unsplash.com/photo-1497366754035-f200968a6e72?auto=format&fit=crop&w=800&q=80", "https://images.unsplash.com/photo-1519741497674-611481863552?auto=format&fit=crop&w=800&q=80", "https://images.unsplash.com/photo-1541614087130-c1c5b7b6ee42?auto=format&fit=crop&w=800&q=80"), "30.572200", "104.066100"),
                    tpl("城市快修", "玉林路24号", "13850000004", "手机和数码设备维修。", "09:00", "21:30", "https://images.unsplash.com/photo-1518770660439-4636190af475?auto=format&fit=crop&w=800&q=80", images("https://images.unsplash.com/photo-1518770660439-4636190af475?auto=format&fit=crop&w=800&q=80", "https://images.unsplash.com/photo-1497366754035-f200968a6e72?auto=format&fit=crop&w=800&q=80", "https://images.unsplash.com/photo-1527515862127-a4fc05baf7a5?auto=format&fit=crop&w=800&q=80"), "30.573000", "104.068000"),
                    tpl("暖心洗衣", "人民南路12号", "13850000005", "干洗和日常洗护。", "08:00", "22:00", "https://images.unsplash.com/photo-1527515862127-a4fc05baf7a5?auto=format&fit=crop&w=800&q=80", images("https://images.unsplash.com/photo-1527515862127-a4fc05baf7a5?auto=format&fit=crop&w=800&q=80", "https://images.unsplash.com/photo-1541614087130-c1c5b7b6ee42?auto=format&fit=crop&w=800&q=80", "https://images.unsplash.com/photo-1519741497674-611481863552?auto=format&fit=crop&w=800&q=80"), "30.572100", "104.067200"),
                    tpl("同城跑腿", "锦绣路9号", "13850000006", "代买代送和临时帮手。", "08:00", "23:00", "https://images.unsplash.com/photo-1516321318423-f06f85e504b3?auto=format&fit=crop&w=800&q=80", images("https://images.unsplash.com/photo-1516321318423-f06f85e504b3?auto=format&fit=crop&w=800&q=80", "https://images.unsplash.com/photo-1497366754035-f200968a6e72?auto=format&fit=crop&w=800&q=80", "https://images.unsplash.com/photo-1527515862127-a4fc05baf7a5?auto=format&fit=crop&w=800&q=80"), "30.573200", "104.066300"),
                    tpl("悦居搬家", "桐梓林路16号", "13850000007", "小型搬家和物品整理。", "08:00", "22:00", "https://images.unsplash.com/photo-1558618666-fcd25c85cd64?auto=format&fit=crop&w=800&q=80", images("https://images.unsplash.com/photo-1558618666-fcd25c85cd64?auto=format&fit=crop&w=800&q=80", "https://images.unsplash.com/photo-1516321318423-f06f85e504b3?auto=format&fit=crop&w=800&q=80", "https://images.unsplash.com/photo-1497366754035-f200968a6e72?auto=format&fit=crop&w=800&q=80"), "30.572600", "104.067800"),
                    tpl("家电管家", "红牌楼路28号", "13850000008", "安装、清洗和保养。", "09:00", "21:00", "https://images.unsplash.com/photo-1497366754035-f200968a6e72?auto=format&fit=crop&w=800&q=80", images("https://images.unsplash.com/photo-1497366754035-f200968a6e72?auto=format&fit=crop&w=800&q=80", "https://images.unsplash.com/photo-1518770660439-4636190af475?auto=format&fit=crop&w=800&q=80", "https://images.unsplash.com/photo-1519741497674-611481863552?auto=format&fit=crop&w=800&q=80"), "30.573800", "104.066500"),
                    tpl("生活驿站", "双楠大道33号", "13850000009", "打印、快递和便民服务。", "08:00", "22:00", "https://images.unsplash.com/photo-1516321318423-f06f85e504b3?auto=format&fit=crop&w=800&q=80", images("https://images.unsplash.com/photo-1516321318423-f06f85e504b3?auto=format&fit=crop&w=800&q=80", "https://images.unsplash.com/photo-1527515862127-a4fc05baf7a5?auto=format&fit=crop&w=800&q=80", "https://images.unsplash.com/photo-1541614087130-c1c5b7b6ee42?auto=format&fit=crop&w=800&q=80"), "30.572400", "104.068200"),
                    tpl("舒心护理", "锦江路15号", "13850000010", "家政护理和上门照护。", "08:00", "20:30", "https://images.unsplash.com/photo-1516549655169-df83a0774514?auto=format&fit=crop&w=800&q=80", images("https://images.unsplash.com/photo-1516549655169-df83a0774514?auto=format&fit=crop&w=800&q=80", "https://images.unsplash.com/photo-1541614087130-c1c5b7b6ee42?auto=format&fit=crop&w=800&q=80", "https://images.unsplash.com/photo-1527515862127-a4fc05baf7a5?auto=format&fit=crop&w=800&q=80"), "30.573100", "104.066900"),
                    tpl("邻里修补铺", "太升南路21号", "13850000011", "修补、改衣和小工具。", "09:00", "21:00", "https://images.unsplash.com/photo-1497366754035-f200968a6e72?auto=format&fit=crop&w=800&q=80", images("https://images.unsplash.com/photo-1497366754035-f200968a6e72?auto=format&fit=crop&w=800&q=80", "https://images.unsplash.com/photo-1519741497674-611481863552?auto=format&fit=crop&w=800&q=80", "https://images.unsplash.com/photo-1541614087130-c1c5b7b6ee42?auto=format&fit=crop&w=800&q=80"), "30.572300", "104.067000"),
                    tpl("好帮手服务社", "一环路西段8号", "13850000012", "生活琐事一站式解决。", "08:30", "22:00", "https://images.unsplash.com/photo-1516321318423-f06f85e504b3?auto=format&fit=crop&w=800&q=80", images("https://images.unsplash.com/photo-1516321318423-f06f85e504b3?auto=format&fit=crop&w=800&q=80", "https://images.unsplash.com/photo-1516549655169-df83a0774514?auto=format&fit=crop&w=800&q=80", "https://images.unsplash.com/photo-1497366754035-f200968a6e72?auto=format&fit=crop&w=800&q=80"), "30.573600", "104.067300"),
                    tpl("城市速达站", "高新区天府三街66号", "13850000013", "同城配送和临时跑腿服务。", "08:00", "23:00", "https://images.unsplash.com/photo-1516321318423-f06f85e504b3?auto=format&fit=crop&w=800&q=80", images("https://images.unsplash.com/photo-1516321318423-f06f85e504b3?auto=format&fit=crop&w=800&q=80", "https://images.unsplash.com/photo-1558618666-fcd25c85cd64?auto=format&fit=crop&w=800&q=80", "https://images.unsplash.com/photo-1497366754035-f200968a6e72?auto=format&fit=crop&w=800&q=80"), "30.574000", "104.068100"),
                    tpl("邻里管家", "锦江区东大街88号", "13850000014", "家务整理和日常照护。", "08:00", "21:00", "https://images.unsplash.com/photo-1541614087130-c1c5b7b6ee42?auto=format&fit=crop&w=800&q=80", images("https://images.unsplash.com/photo-1541614087130-c1c5b7b6ee42?auto=format&fit=crop&w=800&q=80", "https://images.unsplash.com/photo-1516549655169-df83a0774514?auto=format&fit=crop&w=800&q=80", "https://images.unsplash.com/photo-1527515862127-a4fc05baf7a5?auto=format&fit=crop&w=800&q=80"), "30.572900", "104.065700"),
                    tpl("便民百事通", "武侯区科华中路18号", "13850000015", "维修、代办和便民事项。", "08:30", "22:30", "https://images.unsplash.com/photo-1497366754035-f200968a6e72?auto=format&fit=crop&w=800&q=80", images("https://images.unsplash.com/photo-1497366754035-f200968a6e72?auto=format&fit=crop&w=800&q=80", "https://images.unsplash.com/photo-1516321318423-f06f85e504b3?auto=format&fit=crop&w=800&q=80", "https://images.unsplash.com/photo-1519741497674-611481863552?auto=format&fit=crop&w=800&q=80"), "30.573300", "104.066600")
            );
            case "运动健身" -> List.of(
                    tpl("燃动健身", "西湖文化广场18号", "13860000001", "器械区和团课丰富。", "07:00", "22:30", "https://images.unsplash.com/photo-1517836357463-d25dfeac3438?auto=format&fit=crop&w=800&q=80", images("https://images.unsplash.com/photo-1517836357463-d25dfeac3438?auto=format&fit=crop&w=800&q=80", "https://images.unsplash.com/photo-1518611012118-696072aa579a?auto=format&fit=crop&w=800&q=80", "https://images.unsplash.com/photo-1517838277536-f5f99be501cd?auto=format&fit=crop&w=800&q=80"), "30.272200", "120.155100"),
                    tpl("跃动训练营", "文一路29号", "13860000002", "私教和力量训练为主。", "07:00", "22:00", "https://images.unsplash.com/photo-1518611012118-696072aa579a?auto=format&fit=crop&w=800&q=80", images("https://images.unsplash.com/photo-1518611012118-696072aa579a?auto=format&fit=crop&w=800&q=80", "https://images.unsplash.com/photo-1517836357463-d25dfeac3438?auto=format&fit=crop&w=800&q=80", "https://images.unsplash.com/photo-1517838277536-f5f99be501cd?auto=format&fit=crop&w=800&q=80"), "30.273100", "120.156000"),
                    tpl("极限攀岩馆", "体育场路6号", "13860000003", "攀岩和体能挑战。", "09:00", "22:00", "https://images.unsplash.com/photo-1534258936925-c58bed479fcb?auto=format&fit=crop&w=800&q=80", images("https://images.unsplash.com/photo-1534258936925-c58bed479fcb?auto=format&fit=crop&w=800&q=80", "https://images.unsplash.com/photo-1517838277536-f5f99be501cd?auto=format&fit=crop&w=800&q=80", "https://images.unsplash.com/photo-1518611012118-696072aa579a?auto=format&fit=crop&w=800&q=80"), "30.271700", "120.154400"),
                    tpl("晨光瑜伽", "天目山路12号", "13860000004", "瑜伽、拉伸和冥想课程。", "08:00", "21:00", "https://images.unsplash.com/photo-1506629905607-d7f8f1f0e6e5?auto=format&fit=crop&w=800&q=80", images("https://images.unsplash.com/photo-1506629905607-d7f8f1f0e6e5?auto=format&fit=crop&w=800&q=80", "https://images.unsplash.com/photo-1518611012118-696072aa579a?auto=format&fit=crop&w=800&q=80", "https://images.unsplash.com/photo-1517836357463-d25dfeac3438?auto=format&fit=crop&w=800&q=80"), "30.272800", "120.155900"),
                    tpl("锋速球馆", "黄龙路20号", "13860000005", "羽毛球和篮球预约。", "08:00", "23:00", "https://images.unsplash.com/photo-1547347298-4074fc3086f0?auto=format&fit=crop&w=800&q=80", images("https://images.unsplash.com/photo-1547347298-4074fc3086f0?auto=format&fit=crop&w=800&q=80", "https://images.unsplash.com/photo-1518611012118-696072aa579a?auto=format&fit=crop&w=800&q=80", "https://images.unsplash.com/photo-1517838277536-f5f99be501cd?auto=format&fit=crop&w=800&q=80"), "30.273500", "120.155500"),
                    tpl("自在普拉提", "教工路14号", "13860000006", "核心塑形和体态训练。", "08:00", "21:30", "https://images.unsplash.com/photo-1518611012118-696072aa579a?auto=format&fit=crop&w=800&q=80", images("https://images.unsplash.com/photo-1518611012118-696072aa579a?auto=format&fit=crop&w=800&q=80", "https://images.unsplash.com/photo-1506629905607-d7f8f1f0e6e5?auto=format&fit=crop&w=800&q=80", "https://images.unsplash.com/photo-1517836357463-d25dfeac3438?auto=format&fit=crop&w=800&q=80"), "30.271900", "120.154800"),
                    tpl("动力拳击馆", "古墩路26号", "13860000007", "拳击课程和燃脂训练。", "09:00", "22:00", "https://images.unsplash.com/photo-1518611012118-696072aa579a?auto=format&fit=crop&w=800&q=80", images("https://images.unsplash.com/photo-1518611012118-696072aa579a?auto=format&fit=crop&w=800&q=80", "https://images.unsplash.com/photo-1517838277536-f5f99be501cd?auto=format&fit=crop&w=800&q=80", "https://images.unsplash.com/photo-1517836357463-d25dfeac3438?auto=format&fit=crop&w=800&q=80"), "30.272400", "120.156300"),
                    tpl("绿洲泳馆", "文三路33号", "13860000008", "游泳和水上训练。", "07:00", "21:30", "https://images.unsplash.com/photo-1519315901367-f34ff9154487?auto=format&fit=crop&w=800&q=80", images("https://images.unsplash.com/photo-1519315901367-f34ff9154487?auto=format&fit=crop&w=800&q=80", "https://images.unsplash.com/photo-1517836357463-d25dfeac3438?auto=format&fit=crop&w=800&q=80", "https://images.unsplash.com/photo-1518611012118-696072aa579a?auto=format&fit=crop&w=800&q=80"), "30.273000", "120.154900"),
                    tpl("山海骑行社", "莫干山路9号", "13860000009", "骑行装备和路线活动。", "08:00", "20:30", "https://images.unsplash.com/photo-1508593869694-0e7c3a5d4df2?auto=format&fit=crop&w=800&q=80", images("https://images.unsplash.com/photo-1508593869694-0e7c3a5d4df2?auto=format&fit=crop&w=800&q=80", "https://images.unsplash.com/photo-1517836357463-d25dfeac3438?auto=format&fit=crop&w=800&q=80", "https://images.unsplash.com/photo-1517838277536-f5f99be501cd?auto=format&fit=crop&w=800&q=80"), "30.272100", "120.156100"),
                    tpl("晨练空间", "翠苑路15号", "13860000010", "晨练、拉伸和体能课。", "07:00", "21:00", "https://images.unsplash.com/photo-1517838277536-f5f99be501cd?auto=format&fit=crop&w=800&q=80", images("https://images.unsplash.com/photo-1517838277536-f5f99be501cd?auto=format&fit=crop&w=800&q=80", "https://images.unsplash.com/photo-1518611012118-696072aa579a?auto=format&fit=crop&w=800&q=80", "https://images.unsplash.com/photo-1506629905607-d7f8f1f0e6e5?auto=format&fit=crop&w=800&q=80"), "30.273400", "120.155000"),
                    tpl("跃界球场", "学院路28号", "13860000011", "球类运动和约战空间。", "08:00", "23:00", "https://images.unsplash.com/photo-1547347298-4074fc3086f0?auto=format&fit=crop&w=800&q=80", images("https://images.unsplash.com/photo-1547347298-4074fc3086f0?auto=format&fit=crop&w=800&q=80", "https://images.unsplash.com/photo-1517836357463-d25dfeac3438?auto=format&fit=crop&w=800&q=80", "https://images.unsplash.com/photo-1518611012118-696072aa579a?auto=format&fit=crop&w=800&q=80"), "30.271800", "120.154200"),
                    tpl("轻氧运动社", "丰潭路11号", "13860000012", "轻松入门的训练体验。", "08:00", "21:30", "https://images.unsplash.com/photo-1506629905607-d7f8f1f0e6e5?auto=format&fit=crop&w=800&q=80", images("https://images.unsplash.com/photo-1506629905607-d7f8f1f0e6e5?auto=format&fit=crop&w=800&q=80", "https://images.unsplash.com/photo-1517838277536-f5f99be501cd?auto=format&fit=crop&w=800&q=80", "https://images.unsplash.com/photo-1519315901367-f34ff9154487?auto=format&fit=crop&w=800&q=80"), "30.272900", "120.156400"),
                    tpl("潮动健身工坊", "西溪银泰城南区21号", "13860000013", "私教、团课与体态训练。", "07:00", "22:00", "https://images.unsplash.com/photo-1517836357463-d25dfeac3438?auto=format&fit=crop&w=800&q=80", images("https://images.unsplash.com/photo-1517836357463-d25dfeac3438?auto=format&fit=crop&w=800&q=80", "https://images.unsplash.com/photo-1517838277536-f5f99be501cd?auto=format&fit=crop&w=800&q=80", "https://images.unsplash.com/photo-1506629905607-d7f8f1f0e6e5?auto=format&fit=crop&w=800&q=80"), "30.273600", "120.154700"),
                    tpl("云动球馆", "文一西路66号", "13860000014", "球类预约和训练空间。", "08:00", "23:00", "https://images.unsplash.com/photo-1547347298-4074fc3086f0?auto=format&fit=crop&w=800&q=80", images("https://images.unsplash.com/photo-1547347298-4074fc3086f0?auto=format&fit=crop&w=800&q=80", "https://images.unsplash.com/photo-1518611012118-696072aa579a?auto=format&fit=crop&w=800&q=80", "https://images.unsplash.com/photo-1517836357463-d25dfeac3438?auto=format&fit=crop&w=800&q=80"), "30.272000", "120.157000"),
                    tpl("氧气瑜伽馆", "古墩路38号", "13860000015", "瑜伽、普拉提和冥想。", "08:00", "21:00", "https://images.unsplash.com/photo-1506629905607-d7f8f1f0e6e5?auto=format&fit=crop&w=800&q=80", images("https://images.unsplash.com/photo-1506629905607-d7f8f1f0e6e5?auto=format&fit=crop&w=800&q=80", "https://images.unsplash.com/photo-1518611012118-696072aa579a?auto=format&fit=crop&w=800&q=80", "https://images.unsplash.com/photo-1517838277536-f5f99be501cd?auto=format&fit=crop&w=800&q=80"), "30.273800", "120.155800")
            );
            case "教育培训" -> List.of(
                    tpl("启航教育", "中关村大街18号", "13870000001", "综合学科辅导和规划。", "08:30", "21:30", "https://images.unsplash.com/photo-1523240795612-9a054b0db644?auto=format&fit=crop&w=800&q=80", images("https://images.unsplash.com/photo-1523240795612-9a054b0db644?auto=format&fit=crop&w=800&q=80", "https://images.unsplash.com/photo-1522202176988-66273c2fd55f?auto=format&fit=crop&w=800&q=80", "https://images.unsplash.com/photo-1513258496099-48168024aec0?auto=format&fit=crop&w=800&q=80"), "39.984800", "116.307400"),
                    tpl("知行书院", "海淀南路22号", "13870000002", "语数英与学习习惯训练。", "08:30", "21:00", "https://images.unsplash.com/photo-1522202176988-66273c2fd55f?auto=format&fit=crop&w=800&q=80", images("https://images.unsplash.com/photo-1522202176988-66273c2fd55f?auto=format&fit=crop&w=800&q=80", "https://images.unsplash.com/photo-1523240795612-9a054b0db644?auto=format&fit=crop&w=800&q=80", "https://images.unsplash.com/photo-1513258496099-48168024aec0?auto=format&fit=crop&w=800&q=80"), "39.985500", "116.308100"),
                    tpl("未来编程", "学院路36号", "13870000003", "青少年编程和人工智能启蒙。", "09:00", "21:00", "https://images.unsplash.com/photo-1515879218367-8466d910aaa4?auto=format&fit=crop&w=800&q=80", images("https://images.unsplash.com/photo-1515879218367-8466d910aaa4?auto=format&fit=crop&w=800&q=80", "https://images.unsplash.com/photo-1513258496099-48168024aec0?auto=format&fit=crop&w=800&q=80", "https://images.unsplash.com/photo-1522202176988-66273c2fd55f?auto=format&fit=crop&w=800&q=80"), "39.984200", "116.306800"),
                    tpl("星火美术", "北四环西路12号", "13870000004", "绘画、手作和审美培养。", "09:00", "20:30", "https://images.unsplash.com/photo-1513364776144-60967b0f800f?auto=format&fit=crop&w=800&q=80", images("https://images.unsplash.com/photo-1513364776144-60967b0f800f?auto=format&fit=crop&w=800&q=80", "https://images.unsplash.com/photo-1522202176988-66273c2fd55f?auto=format&fit=crop&w=800&q=80", "https://images.unsplash.com/photo-1523240795612-9a054b0db644?auto=format&fit=crop&w=800&q=80"), "39.985100", "116.309000"),
                    tpl("研途英语", "知春路25号", "13870000005", "英语口语和考试训练。", "08:00", "21:30", "https://images.unsplash.com/photo-1491841550275-ad7854e35ca6?auto=format&fit=crop&w=800&q=80", images("https://images.unsplash.com/photo-1491841550275-ad7854e35ca6?auto=format&fit=crop&w=800&q=80", "https://images.unsplash.com/photo-1523240795612-9a054b0db644?auto=format&fit=crop&w=800&q=80", "https://images.unsplash.com/photo-1522202176988-66273c2fd55f?auto=format&fit=crop&w=800&q=80"), "39.984900", "116.307900"),
                    tpl("思维工坊", "五道口路16号", "13870000006", "逻辑思维和科学启蒙。", "09:00", "21:00", "https://images.unsplash.com/photo-1558021212-51b6ecfa0db9?auto=format&fit=crop&w=800&q=80", images("https://images.unsplash.com/photo-1558021212-51b6ecfa0db9?auto=format&fit=crop&w=800&q=80", "https://images.unsplash.com/photo-1515879218367-8466d910aaa4?auto=format&fit=crop&w=800&q=80", "https://images.unsplash.com/photo-1522202176988-66273c2fd55f?auto=format&fit=crop&w=800&q=80"), "39.985700", "116.308500"),
                    tpl("优学成长馆", "苏州街8号", "13870000007", "学习规划和课后辅导。", "08:30", "21:30", "https://images.unsplash.com/photo-1522202176988-66273c2fd55f?auto=format&fit=crop&w=800&q=80", images("https://images.unsplash.com/photo-1522202176988-66273c2fd55f?auto=format&fit=crop&w=800&q=80", "https://images.unsplash.com/photo-1513258496099-48168024aec0?auto=format&fit=crop&w=800&q=80", "https://images.unsplash.com/photo-1491841550275-ad7854e35ca6?auto=format&fit=crop&w=800&q=80"), "39.984500", "116.307200"),
                    tpl("文星艺术社", "清华东路31号", "13870000008", "艺术兴趣和展示课程。", "09:00", "20:30", "https://images.unsplash.com/photo-1513364776144-60967b0f800f?auto=format&fit=crop&w=800&q=80", images("https://images.unsplash.com/photo-1513364776144-60967b0f800f?auto=format&fit=crop&w=800&q=80", "https://images.unsplash.com/photo-1523240795612-9a054b0db644?auto=format&fit=crop&w=800&q=80", "https://images.unsplash.com/photo-1522202176988-66273c2fd55f?auto=format&fit=crop&w=800&q=80"), "39.985300", "116.306500"),
                    tpl("启智阅读馆", "西土城路10号", "13870000009", "阅读、表达和写作训练。", "09:00", "21:00", "https://images.unsplash.com/photo-1481627834876-b7833e8f5570?auto=format&fit=crop&w=800&q=80", images("https://images.unsplash.com/photo-1481627834876-b7833e8f5570?auto=format&fit=crop&w=800&q=80", "https://images.unsplash.com/photo-1522202176988-66273c2fd55f?auto=format&fit=crop&w=800&q=80", "https://images.unsplash.com/photo-1491841550275-ad7854e35ca6?auto=format&fit=crop&w=800&q=80"), "39.984100", "116.308900"),
                    tpl("成长课堂", "万泉河路14号", "13870000010", "综合素养和托管服务。", "08:00", "21:00", "https://images.unsplash.com/photo-1481627834876-b7833e8f5570?auto=format&fit=crop&w=800&q=80", images("https://images.unsplash.com/photo-1481627834876-b7833e8f5570?auto=format&fit=crop&w=800&q=80", "https://images.unsplash.com/photo-1523240795612-9a054b0db644?auto=format&fit=crop&w=800&q=80", "https://images.unsplash.com/photo-1513258496099-48168024aec0?auto=format&fit=crop&w=800&q=80"), "39.985000", "116.307600"),
                    tpl("新知实验室", "成府路29号", "13870000011", "理科启蒙和实验体验。", "09:00", "21:30", "https://images.unsplash.com/photo-1509228627152-72ae9ae6848d?auto=format&fit=crop&w=800&q=80", images("https://images.unsplash.com/photo-1509228627152-72ae9ae6848d?auto=format&fit=crop&w=800&q=80", "https://images.unsplash.com/photo-1515879218367-8466d910aaa4?auto=format&fit=crop&w=800&q=80", "https://images.unsplash.com/photo-1558021212-51b6ecfa0db9?auto=format&fit=crop&w=800&q=80"), "39.984700", "116.306900"),
                    tpl("慧学中心", "北清路11号", "13870000012", "个性化学习方案。", "08:30", "21:30", "https://images.unsplash.com/photo-1491841550275-ad7854e35ca6?auto=format&fit=crop&w=800&q=80", images("https://images.unsplash.com/photo-1491841550275-ad7854e35ca6?auto=format&fit=crop&w=800&q=80", "https://images.unsplash.com/photo-1481627834876-b7833e8f5570?auto=format&fit=crop&w=800&q=80", "https://images.unsplash.com/photo-1513258496099-48168024aec0?auto=format&fit=crop&w=800&q=80"), "39.985800", "116.308200"),
                    tpl("启思学堂", "中关村软件园二期10号", "13870000013", "学科提升与习惯养成。", "08:30", "21:30", "https://images.unsplash.com/photo-1523240795612-9a054b0db644?auto=format&fit=crop&w=800&q=80", images("https://images.unsplash.com/photo-1523240795612-9a054b0db644?auto=format&fit=crop&w=800&q=80", "https://images.unsplash.com/photo-1491841550275-ad7854e35ca6?auto=format&fit=crop&w=800&q=80", "https://images.unsplash.com/photo-1515879218367-8466d910aaa4?auto=format&fit=crop&w=800&q=80"), "39.986100", "116.309300"),
                    tpl("墨香阅读社", "清华园南路18号", "13870000014", "阅读、写作和表达训练。", "09:00", "21:00", "https://images.unsplash.com/photo-1481627834876-b7833e8f5570?auto=format&fit=crop&w=800&q=80", images("https://images.unsplash.com/photo-1481627834876-b7833e8f5570?auto=format&fit=crop&w=800&q=80", "https://images.unsplash.com/photo-1522202176988-66273c2fd55f?auto=format&fit=crop&w=800&q=80", "https://images.unsplash.com/photo-1513258496099-48168024aec0?auto=format&fit=crop&w=800&q=80"), "39.983900", "116.307900"),
                    tpl("学研实验社", "上地信息路32号", "13870000015", "科学实验和探究课程。", "09:00", "21:30", "https://images.unsplash.com/photo-1509228627152-72ae9ae6848d?auto=format&fit=crop&w=800&q=80", images("https://images.unsplash.com/photo-1509228627152-72ae9ae6848d?auto=format&fit=crop&w=800&q=80", "https://images.unsplash.com/photo-1515879218367-8466d910aaa4?auto=format&fit=crop&w=800&q=80", "https://images.unsplash.com/photo-1558021212-51b6ecfa0db9?auto=format&fit=crop&w=800&q=80"), "39.985900", "116.306400")
            );
            case "医疗健康" -> List.of(
                    tpl("仁和诊所", "人民路18号", "13880000001", "基础问诊和健康咨询。", "08:30", "21:00", "https://images.unsplash.com/photo-1532938911079-1b06ac7ceec7?auto=format&fit=crop&w=800&q=80", images("https://images.unsplash.com/photo-1532938911079-1b06ac7ceec7?auto=format&fit=crop&w=800&q=80", "https://images.unsplash.com/photo-1580281657527-47f249e8f8f7?auto=format&fit=crop&w=800&q=80", "https://images.unsplash.com/photo-1576091160550-2173dba999ef?auto=format&fit=crop&w=800&q=80"), "30.657000", "104.065000"),
                    tpl("安康门诊", "春熙路22号", "13880000002", "常见病诊疗和复诊管理。", "08:30", "21:00", "https://images.unsplash.com/photo-1580281657527-47f249e8f8f7?auto=format&fit=crop&w=800&q=80", images("https://images.unsplash.com/photo-1580281657527-47f249e8f8f7?auto=format&fit=crop&w=800&q=80", "https://images.unsplash.com/photo-1532938911079-1b06ac7ceec7?auto=format&fit=crop&w=800&q=80", "https://images.unsplash.com/photo-1576091160550-2173dba999ef?auto=format&fit=crop&w=800&q=80"), "30.657800", "104.066200"),
                    tpl("同济口腔", "锦江大道36号", "13880000003", "口腔检查与护理。", "09:00", "20:30", "https://images.unsplash.com/photo-1606811971618-4486d14f3f99?auto=format&fit=crop&w=800&q=80", images("https://images.unsplash.com/photo-1606811971618-4486d14f3f99?auto=format&fit=crop&w=800&q=80", "https://images.unsplash.com/photo-1580281657527-47f249e8f8f7?auto=format&fit=crop&w=800&q=80", "https://images.unsplash.com/photo-1532938911079-1b06ac7ceec7?auto=format&fit=crop&w=800&q=80"), "30.656600", "104.064800"),
                    tpl("颐和中医馆", "科华南路12号", "13880000004", "中医调理与养护。", "09:00", "21:00", "https://images.unsplash.com/photo-1519494026892-80bbd2d6fd0d?auto=format&fit=crop&w=800&q=80", images("https://images.unsplash.com/photo-1519494026892-80bbd2d6fd0d?auto=format&fit=crop&w=800&q=80", "https://images.unsplash.com/photo-1532938911079-1b06ac7ceec7?auto=format&fit=crop&w=800&q=80", "https://images.unsplash.com/photo-1576091160550-2173dba999ef?auto=format&fit=crop&w=800&q=80"), "30.657400", "104.067000"),
                    tpl("华康体检中心", "玉双路25号", "13880000005", "基础体检和报告解读。", "08:00", "18:00", "https://images.unsplash.com/photo-1579684385127-1ef15d508118?auto=format&fit=crop&w=800&q=80", images("https://images.unsplash.com/photo-1579684385127-1ef15d508118?auto=format&fit=crop&w=800&q=80", "https://images.unsplash.com/photo-1579684385127-1ef15d508118?auto=format&fit=crop&w=800&q=80", "https://images.unsplash.com/photo-1580281657527-47f249e8f8f7?auto=format&fit=crop&w=800&q=80"), "30.656900", "104.065900"),
                    tpl("安心护理站", "红星路16号", "13880000006", "康复护理与随访服务。", "08:30", "20:30", "https://images.unsplash.com/photo-1579684283418-7a0dfc0f8a63?auto=format&fit=crop&w=800&q=80", images("https://images.unsplash.com/photo-1579684283418-7a0dfc0f8a63?auto=format&fit=crop&w=800&q=80", "https://images.unsplash.com/photo-1576091160550-2173dba999ef?auto=format&fit=crop&w=800&q=80", "https://images.unsplash.com/photo-1532938911079-1b06ac7ceec7?auto=format&fit=crop&w=800&q=80"), "30.658000", "104.066800"),
                    tpl("益寿门诊", "太古里街8号", "13880000007", "慢病管理和健康档案。", "08:30", "21:00", "https://images.unsplash.com/photo-1579684385127-1ef15d508118?auto=format&fit=crop&w=800&q=80", images("https://images.unsplash.com/photo-1579684385127-1ef15d508118?auto=format&fit=crop&w=800&q=80", "https://images.unsplash.com/photo-1532938911079-1b06ac7ceec7?auto=format&fit=crop&w=800&q=80", "https://images.unsplash.com/photo-1580281657527-47f249e8f8f7?auto=format&fit=crop&w=800&q=80"), "30.657200", "104.064600"),
                    tpl("康宁药房", "东风路31号", "13880000008", "处方药和日常健康用品。", "08:00", "22:00", "https://images.unsplash.com/photo-1587854692152-cbe660dbde88?auto=format&fit=crop&w=800&q=80", images("https://images.unsplash.com/photo-1587854692152-cbe660dbde88?auto=format&fit=crop&w=800&q=80", "https://images.unsplash.com/photo-1579684385127-1ef15d508118?auto=format&fit=crop&w=800&q=80", "https://images.unsplash.com/photo-1576091160550-2173dba999ef?auto=format&fit=crop&w=800&q=80"), "30.656700", "104.067200"),
                    tpl("博爱诊室", "西大街10号", "13880000009", "家庭医生和健康管理。", "08:30", "21:00", "https://images.unsplash.com/photo-1532938911079-1b06ac7ceec7?auto=format&fit=crop&w=800&q=80", images("https://images.unsplash.com/photo-1532938911079-1b06ac7ceec7?auto=format&fit=crop&w=800&q=80", "https://images.unsplash.com/photo-1576091160550-2173dba999ef?auto=format&fit=crop&w=800&q=80", "https://images.unsplash.com/photo-1580281657527-47f249e8f8f7?auto=format&fit=crop&w=800&q=80"), "30.657900", "104.065400"),
                    tpl("悦康口腔", "总府路14号", "13880000010", "牙科检查和洁治。", "09:00", "20:30", "https://images.unsplash.com/photo-1606811971618-4486d14f3f99?auto=format&fit=crop&w=800&q=80", images("https://images.unsplash.com/photo-1606811971618-4486d14f3f99?auto=format&fit=crop&w=800&q=80", "https://images.unsplash.com/photo-1580281657527-47f249e8f8f7?auto=format&fit=crop&w=800&q=80", "https://images.unsplash.com/photo-1576091160550-2173dba999ef?auto=format&fit=crop&w=800&q=80"), "30.656500", "104.066100"),
                    tpl("康泰门诊", "红照壁路20号", "13880000011", "便捷诊疗和复诊预约。", "08:30", "21:00", "https://images.unsplash.com/photo-1579684385127-1ef15d508118?auto=format&fit=crop&w=800&q=80", images("https://images.unsplash.com/photo-1579684385127-1ef15d508118?auto=format&fit=crop&w=800&q=80", "https://images.unsplash.com/photo-1532938911079-1b06ac7ceec7?auto=format&fit=crop&w=800&q=80", "https://images.unsplash.com/photo-1587854692152-cbe660dbde88?auto=format&fit=crop&w=800&q=80"), "30.657600", "104.067100"),
                    tpl("清和养护中心", "春熙南路11号", "13880000012", "慢病和康复辅助。", "08:30", "20:30", "https://images.unsplash.com/photo-1579684283418-7a0dfc0f8a63?auto=format&fit=crop&w=800&q=80", images("https://images.unsplash.com/photo-1579684283418-7a0dfc0f8a63?auto=format&fit=crop&w=800&q=80", "https://images.unsplash.com/photo-1576091160550-2173dba999ef?auto=format&fit=crop&w=800&q=80", "https://images.unsplash.com/photo-1587854692152-cbe660dbde88?auto=format&fit=crop&w=800&q=80"), "30.656800", "104.064900"),
                    tpl("仁心护理站", "锦江区东大街88号", "13880000013", "上门护理和康复陪护。", "08:30", "20:30", "https://images.unsplash.com/photo-1579684283418-7a0dfc0f8a63?auto=format&fit=crop&w=800&q=80", images("https://images.unsplash.com/photo-1579684283418-7a0dfc0f8a63?auto=format&fit=crop&w=800&q=80", "https://images.unsplash.com/photo-1532938911079-1b06ac7ceec7?auto=format&fit=crop&w=800&q=80", "https://images.unsplash.com/photo-1576091160550-2173dba999ef?auto=format&fit=crop&w=800&q=80"), "30.657300", "104.066300"),
                    tpl("康宁健康馆", "武侯区科华北路28号", "13880000014", "健康管理与基础理疗。", "09:00", "21:00", "https://images.unsplash.com/photo-1579684385127-1ef15d508118?auto=format&fit=crop&w=800&q=80", images("https://images.unsplash.com/photo-1579684385127-1ef15d508118?auto=format&fit=crop&w=800&q=80", "https://images.unsplash.com/photo-1580281657527-47f249e8f8f7?auto=format&fit=crop&w=800&q=80", "https://images.unsplash.com/photo-1587854692152-cbe660dbde88?auto=format&fit=crop&w=800&q=80"), "30.658200", "104.066700"),
                    tpl("安泰口腔中心", "成华区建设路22号", "13880000015", "洁牙、检查和种植咨询。", "09:00", "20:30", "https://images.unsplash.com/photo-1606811971618-4486d14f3f99?auto=format&fit=crop&w=800&q=80", images("https://images.unsplash.com/photo-1606811971618-4486d14f3f99?auto=format&fit=crop&w=800&q=80", "https://images.unsplash.com/photo-1579684385127-1ef15d508118?auto=format&fit=crop&w=800&q=80", "https://images.unsplash.com/photo-1532938911079-1b06ac7ceec7?auto=format&fit=crop&w=800&q=80"), "30.656200", "104.065600")
            );
            default -> List.of();
        };
    }

    private MerchantTemplate tpl(String name, String address, String phone, String description,
                                 String openingTime, String closingTime, String coverImage, String images,
                                 String latitude, String longitude) {
        return new MerchantTemplate(name, address, phone, description,
                LocalTime.parse(openingTime), LocalTime.parse(closingTime), coverImage, images,
                new BigDecimal(latitude), new BigDecimal(longitude));
    }

    private boolean needsStableDemoCover(String coverImage, String merchantName) {
        return coverImage == null
                || coverImage.isBlank()
                || isRemoteDemoCover(coverImage)
                || isLegacyCategoryCover(coverImage)
                || isKnownLegacyMissingCoverMerchant(merchantName);
    }

    private boolean isLegacyCategoryCover(String coverImage) {
        if (coverImage == null) {
            return false;
        }
        return switch (coverImage) {
            case "/demo-covers/food.svg",
                 "/demo-covers/hotel.svg",
                 "/demo-covers/entertainment.svg",
                 "/demo-covers/shopping.svg",
                 "/demo-covers/life-service.svg",
                 "/demo-covers/fitness.svg",
                 "/demo-covers/education.svg",
                 "/demo-covers/health.svg" -> true;
            default -> false;
        };
    }

    private boolean isKnownLegacyMissingCoverMerchant(String merchantName) {
        if (merchantName == null) {
            return false;
        }
        return merchantName.contains("谷香")
                || merchantName.contains("幻境密室")
                || merchantName.contains("王府井百货");
    }

    private String stableCoverImage(String merchantName, String categoryName) {
        if (merchantName != null && merchantName.contains("谷香")) {
            return "/demo-covers/bakery.svg";
        }
        if (merchantName != null && merchantName.contains("幻境密室")) {
            return "/demo-covers/escape-room.svg";
        }
        if (merchantName != null && merchantName.contains("王府井百货")) {
            return "/demo-covers/department-store.svg";
        }
        return pickMerchantCover(categoryName, stableImageSeed(merchantName, categoryName));
    }

    private String merchantCoverImage(String merchantName, String templateCoverImage, String categoryName) {
        // 模板里的远程图在本地开发环境经常加载失败，统一落到本地差异化封面。
        if (!isKnownLegacyMissingCoverMerchant(merchantName)
                && templateCoverImage != null
                && !templateCoverImage.isBlank()
                && !isRemoteDemoCover(templateCoverImage)) {
            return templateCoverImage;
        }
        return stableCoverImage(merchantName, categoryName);
    }

    private String merchantImages(String merchantName, String templateCoverImage, String categoryName, String originalImages) {
        if (isKnownLegacyMissingCoverMerchant(merchantName)) {
            String cover = stableCoverImage(merchantName, categoryName);
            return images(cover,
                    pickMerchantCover(categoryName, stableImageSeed(merchantName, categoryName) + 1),
                    pickMerchantCover(categoryName, stableImageSeed(merchantName, categoryName) + 2));
        }
        if (originalImages != null && !originalImages.isBlank() && !containsUnstableImage(originalImages)) {
            return originalImages;
        }
        int seed = stableImageSeed(merchantName, categoryName);
        return images(merchantCoverImage(merchantName, templateCoverImage, categoryName),
                pickMerchantCover(categoryName, seed + 1),
                pickMerchantCover(categoryName, seed + 2));
    }

    private String pickMerchantCover(String categoryName, int seed) {
        return pickCover(merchantCoverPool(categoryName), seed);
    }

    private List<String> merchantCoverPool(String categoryName) {
        return switch (categoryName) {
            case "美食" -> List.of(
                    "/demo-covers/food-seafood.svg",
                    "/demo-covers/food-bistro.svg",
                    "/demo-covers/food-noodles.svg",
                    "/demo-covers/food-grill.svg",
                    "/demo-covers/food-hotpot.svg",
                    "/demo-covers/food-bakery.svg",
                    "/demo-covers/food-western.svg",
                    "/demo-covers/food-canteen.svg"
            );
            case "休闲娱乐" -> List.of(
                    "/demo-covers/fun-ktv.svg",
                    "/demo-covers/fun-cinema.svg",
                    "/demo-covers/fun-boardgame.svg",
                    "/demo-covers/fun-bowling.svg",
                    "/demo-covers/fun-theater.svg",
                    "/demo-covers/escape-room.svg"
            );
            case "购物" -> List.of(
                    "/demo-covers/shop-mall.svg",
                    "/demo-covers/shop-boutique.svg",
                    "/demo-covers/shop-beauty.svg",
                    "/demo-covers/shop-home.svg",
                    "/demo-covers/department-store.svg"
            );
            case "酒店" -> List.of(
                    "/demo-covers/hotel-room.svg",
                    "/demo-covers/hotel-lobby.svg",
                    "/demo-covers/hotel-suite.svg",
                    "/demo-covers/hotel-tea.svg"
            );
            case "生活服务" -> List.of(
                    "/demo-covers/service-clean.svg",
                    "/demo-covers/service-laundry.svg",
                    "/demo-covers/service-pet.svg",
                    "/demo-covers/service-repair.svg"
            );
            case "运动健身" -> List.of(
                    "/demo-covers/fitness-yoga.svg",
                    "/demo-covers/fitness-cycle.svg",
                    "/demo-covers/fitness-boxing.svg",
                    "/demo-covers/fitness-pool.svg"
            );
            case "教育培训" -> List.of(
                    "/demo-covers/education-reading.svg",
                    "/demo-covers/education-coding.svg",
                    "/demo-covers/education-art.svg",
                    "/demo-covers/education-science.svg"
            );
            case "医疗健康" -> List.of(
                    "/demo-covers/health-clinic.svg",
                    "/demo-covers/health-dental.svg",
                    "/demo-covers/health-pharmacy.svg",
                    "/demo-covers/health-care.svg"
            );
            default -> List.of(defaultCoverImage(categoryName));
        };
    }

    private String defaultCoverImage(String categoryName) {
        return switch (categoryName) {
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

    private String postCoverImage(String categoryName, String merchantImages, String merchantCoverImage, int seedIndex) {
        List<String> imageList = parseImageUrls(merchantImages);
        if (!imageList.isEmpty() && imageList.stream().noneMatch(this::isRemoteDemoCover)) {
            return imageList.get(Math.abs(seedIndex - 1) % imageList.size());
        }
        if (merchantCoverImage != null && !merchantCoverImage.isBlank() && !isRemoteDemoCover(merchantCoverImage)) {
            return merchantCoverImage;
        }
        return postFallbackCoverImage(categoryName, seedIndex);
    }

    private String postFallbackCoverImage(String categoryName, int seedIndex) {
        List<String> pool = switch (categoryName) {
            case "美食" -> List.of(
                    "/demo-covers/post-food.svg",
                    "/demo-covers/food-seafood.svg",
                    "/demo-covers/food-bistro.svg",
                    "/demo-covers/food-noodles.svg",
                    "/demo-covers/food-grill.svg",
                    "/demo-covers/food-hotpot.svg",
                    "/demo-covers/food-bakery.svg",
                    "/demo-covers/food-western.svg"
            );
            case "休闲娱乐" -> List.of(
                    "/demo-covers/post-scene.svg",
                    "/demo-covers/fun-ktv.svg",
                    "/demo-covers/fun-cinema.svg",
                    "/demo-covers/fun-boardgame.svg",
                    "/demo-covers/fun-bowling.svg",
                    "/demo-covers/fun-theater.svg"
            );
            case "购物" -> List.of(
                    "/demo-covers/shop-mall.svg",
                    "/demo-covers/shop-boutique.svg",
                    "/demo-covers/shop-beauty.svg",
                    "/demo-covers/shop-home.svg",
                    "/demo-covers/department-store.svg"
            );
            case "酒店" -> List.of(
                    "/demo-covers/hotel-room.svg",
                    "/demo-covers/hotel-lobby.svg",
                    "/demo-covers/hotel-suite.svg",
                    "/demo-covers/hotel-tea.svg",
                    "/demo-covers/post-life.svg"
            );
            case "生活服务" -> List.of(
                    "/demo-covers/service-clean.svg",
                    "/demo-covers/service-laundry.svg",
                    "/demo-covers/service-pet.svg",
                    "/demo-covers/service-repair.svg",
                    "/demo-covers/post-life.svg"
            );
            case "运动健身" -> List.of(
                    "/demo-covers/fitness-yoga.svg",
                    "/demo-covers/fitness-cycle.svg",
                    "/demo-covers/fitness-boxing.svg",
                    "/demo-covers/fitness-pool.svg",
                    "/demo-covers/post-scene.svg"
            );
            case "教育培训" -> List.of(
                    "/demo-covers/education-reading.svg",
                    "/demo-covers/education-coding.svg",
                    "/demo-covers/education-art.svg",
                    "/demo-covers/education-science.svg",
                    "/demo-covers/post-life.svg"
            );
            case "医疗健康" -> List.of(
                    "/demo-covers/health-clinic.svg",
                    "/demo-covers/health-dental.svg",
                    "/demo-covers/health-pharmacy.svg",
                    "/demo-covers/health-care.svg",
                    "/demo-covers/post-life.svg"
            );
            default -> List.of(
                    "/demo-covers/post-food.svg",
                    "/demo-covers/post-scene.svg",
                    "/demo-covers/post-life.svg",
                    defaultCoverImage(categoryName)
            );
        };
        return pickCover(pool, seedIndex);
    }

    private String pickCover(List<String> pool, int seedIndex) {
        if (pool == null || pool.isEmpty()) {
            return defaultCoverImage("");
        }
        return pool.get(Math.floorMod(seedIndex, pool.size()));
    }

    private int stableImageSeed(Object... parts) {
        return Math.abs(String.join("|", java.util.Arrays.stream(parts)
                .map(part -> part == null ? "" : String.valueOf(part))
                .toList()).hashCode());
    }

    private List<String> parseImageUrls(String images) {
        if (images == null || images.isBlank()) {
            return List.of();
        }
        String normalized = images.trim();
        if (normalized.startsWith("[") && normalized.endsWith("]")) {
            normalized = normalized.substring(1, normalized.length() - 1);
        }
        String[] parts = normalized.split(",");
        return java.util.Arrays.stream(parts)
                .map(String::trim)
                .map(value -> value.replaceAll("^\"|\"$", ""))
                .filter(value -> !value.isBlank())
                .toList();
    }

    private String normalizeAddress(String categoryName, String address) {
        if (address == null || address.isBlank()) {
            return address;
        }
        if (address.startsWith("北京") || address.startsWith("上海") || address.startsWith("广州")
                || address.startsWith("深圳") || address.startsWith("成都") || address.startsWith("杭州")) {
            return address;
        }
        String city = switch (categoryName) {
            case "美食" -> "北京市";
            case "酒店" -> "上海市";
            case "休闲娱乐" -> "深圳市";
            case "购物" -> "广州市";
            case "生活服务" -> "成都市";
            case "运动健身" -> "杭州市";
            case "教育培训" -> "北京市";
            case "医疗健康" -> "成都市";
            default -> "北京市";
        };
        String district = switch (categoryName) {
            case "美食" -> "朝阳区";
            case "酒店" -> "浦东新区";
            case "休闲娱乐" -> "南山区";
            case "购物" -> "天河区";
            case "生活服务" -> "武侯区";
            case "运动健身" -> "西湖区";
            case "教育培训" -> "海淀区";
            case "医疗健康" -> "锦江区";
            default -> "朝阳区";
        };
        String normalized = address;
        if (!normalized.startsWith("北京市") && !normalized.startsWith("上海市") && !normalized.startsWith("深圳市")
                && !normalized.startsWith("广州市") && !normalized.startsWith("成都市") && !normalized.startsWith("杭州市")) {
            normalized = city + district + normalized;
        }
        return normalized;
    }

    private String images(String... urls) {
        return "[" + String.join(",", java.util.Arrays.stream(urls)
                .map(url -> "\"" + url + "\"")
                .toList()) + "]";
    }

    private record MerchantTemplate(
            String name,
            String address,
            String phone,
            String description,
            LocalTime openingTime,
            LocalTime closingTime,
            String coverImage,
            String images,
            BigDecimal latitude,
            BigDecimal longitude
    ) {}

    private record PackageSeed(
            String title,
            String content,
            BigDecimal originalPrice,
            BigDecimal salePrice
    ) {}
}
