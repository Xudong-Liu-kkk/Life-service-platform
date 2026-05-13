package com.example.module.favorite.service;

import java.util.List;
import java.util.Map;

public interface FavoriteService {

    /** 切换收藏状态（收藏/取消收藏）返回是否已收藏 */
    boolean toggle(Long merchantId, Long userId);

    /** 我的收藏（返回商家简要信息） */
    List<Map<String, Object>> listMyFavorites(Long userId);

    /** 检查是否已收藏 */
    boolean isFavorited(Long merchantId, Long userId);
}
