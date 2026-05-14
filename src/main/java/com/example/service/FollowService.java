package com.example.service;

import com.example.vo.UserProfileVO;

import java.util.List;
import java.util.Map;

public interface FollowService {

    /** 关注/取消关注，返回是否已关注 */
    boolean toggle(Long followeeId, Long followerId);

    /** 查看他人主页 */
    UserProfileVO getProfile(Long userId, Long currentUserId);

    /** 某人的关注列表 */
    List<Map<String, Object>> getFollowing(Long userId);

    /** 某人的粉丝列表 */
    List<Map<String, Object>> getFollowers(Long userId);
}
