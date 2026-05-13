package com.example.module.favorite.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.example.module.favorite.entity.Favorite;
import com.example.module.favorite.mapper.FavoriteMapper;
import com.example.module.favorite.service.FavoriteService;
import com.example.module.merchant.entity.Merchant;
import com.example.module.merchant.mapper.CategoryMapper;
import com.example.module.merchant.mapper.MerchantMapper;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.util.*;
import java.util.stream.Collectors;

@Service
public class FavoriteServiceImpl implements FavoriteService {

    @Autowired private FavoriteMapper favoriteMapper;
    @Autowired private MerchantMapper merchantMapper;
    @Autowired private CategoryMapper categoryMapper;

    @Override
    public boolean toggle(Long merchantId, Long userId) {
        Favorite exist = favoriteMapper.selectOne(new LambdaQueryWrapper<Favorite>()
                .eq(Favorite::getUserId, userId)
                .eq(Favorite::getMerchantId, merchantId));

        if (exist != null) {
            favoriteMapper.deleteById(exist.getId());
            return false;
        } else {
            Favorite f = new Favorite();
            f.setUserId(userId);
            f.setMerchantId(merchantId);
            favoriteMapper.insert(f);
            return true;
        }
    }

    @Override
    public List<Map<String, Object>> listMyFavorites(Long userId) {
        List<Favorite> favs = favoriteMapper.selectList(
                new LambdaQueryWrapper<Favorite>()
                        .eq(Favorite::getUserId, userId)
                        .orderByDesc(Favorite::getCreatedAt));

        if (favs.isEmpty()) return List.of();

        Set<Long> merchantIds = favs.stream().map(Favorite::getMerchantId).collect(Collectors.toSet());
        List<Merchant> merchants = merchantMapper.selectBatchIds(merchantIds);

        return merchants.stream().map(m -> {
            Map<String, Object> map = new HashMap<>();
            map.put("id", m.getId());
            map.put("name", m.getName());
            map.put("address", m.getAddress());
            map.put("coverImage", m.getCoverImage());
            if (m.getCategoryId() != null) {
                var cat = categoryMapper.selectById(m.getCategoryId());
                map.put("categoryName", cat != null ? cat.getName() : "");
            }
            return map;
        }).collect(Collectors.toList());
    }

    @Override
    public boolean isFavorited(Long merchantId, Long userId) {
        return favoriteMapper.selectCount(new LambdaQueryWrapper<Favorite>()
                .eq(Favorite::getUserId, userId)
                .eq(Favorite::getMerchantId, merchantId)) > 0;
    }
}
