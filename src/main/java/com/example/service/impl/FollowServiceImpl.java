package com.example.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.example.entity.*;
import com.example.mapper.*;
import com.example.service.FollowService;
import com.example.vo.UserProfileVO;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.util.*;
import java.util.stream.Collectors;

@Service
public class FollowServiceImpl implements FollowService {

    @Autowired private FollowMapper followMapper;
    @Autowired private UserMapper userMapper;
    @Autowired private PostMapper postMapper;
    @Autowired private PostLikeMapper postLikeMapper;
    @Autowired private com.example.mapper.ReviewMapper reviewMapper;

    @Override
    public boolean toggle(Long followeeId, Long followerId) {
        Follow exist = followMapper.selectOne(new LambdaQueryWrapper<Follow>()
                .eq(Follow::getFollowerId, followerId)
                .eq(Follow::getFolloweeId, followeeId));
        if (exist != null) {
            followMapper.deleteById(exist.getId());
            return false;
        } else {
            Follow f = new Follow();
            f.setFollowerId(followerId);
            f.setFolloweeId(followeeId);
            followMapper.insert(f);
            return true;
        }
    }

    @Override
    public UserProfileVO getProfile(Long userId, Long currentUserId) {
        User user = userMapper.selectById(userId);
        if (user == null) return null;

        // 笔记数
        long postCount = postMapper.selectCount(new LambdaQueryWrapper<Post>()
                .eq(Post::getUserId, userId).eq(Post::getStatus, 1));
        // 评价数
        long reviewCount = reviewMapper.selectCount(new LambdaQueryWrapper<com.example.entity.Review>()
                .eq(com.example.entity.Review::getUserId, userId));
        // 获赞数（所有笔记的 likeCount 之和）
        List<Post> posts = postMapper.selectList(new LambdaQueryWrapper<Post>()
                .eq(Post::getUserId, userId).eq(Post::getStatus, 1));
        int likeCount = posts.stream().mapToInt(p -> p.getLikeCount() != null ? p.getLikeCount() : 0).sum();
        // 关注数和粉丝数
        long followingCount = followMapper.selectCount(new LambdaQueryWrapper<Follow>()
                .eq(Follow::getFollowerId, userId));
        long followerCount = followMapper.selectCount(new LambdaQueryWrapper<Follow>()
                .eq(Follow::getFolloweeId, userId));
        // 是否已关注
        boolean followed = false;
        if (currentUserId != null && !currentUserId.equals(userId)) {
            followed = followMapper.selectCount(new LambdaQueryWrapper<Follow>()
                    .eq(Follow::getFollowerId, currentUserId)
                    .eq(Follow::getFolloweeId, userId)) > 0;
        }

        return UserProfileVO.builder()
                .id(user.getId()).username(user.getUsername())
                .avatar(user.getAvatar()).phone(user.getPhone())
                .role(user.getRole())
                .postCount((int) postCount).reviewCount((int) reviewCount)
                .likeCount(likeCount)
                .followerCount((int) followerCount).followingCount((int) followingCount)
                .followed(followed)
                .build();
    }

    @Override
    public List<Map<String, Object>> getFollowing(Long userId) {
        List<Follow> follows = followMapper.selectList(new LambdaQueryWrapper<Follow>()
                .eq(Follow::getFollowerId, userId).orderByDesc(Follow::getCreatedAt));
        return buildUserList(follows, true);
    }

    @Override
    public List<Map<String, Object>> getFollowers(Long userId) {
        List<Follow> follows = followMapper.selectList(new LambdaQueryWrapper<Follow>()
                .eq(Follow::getFolloweeId, userId).orderByDesc(Follow::getCreatedAt));
        return buildUserList(follows, false);
    }

    private List<Map<String, Object>> buildUserList(List<Follow> follows, boolean isFollowing) {
        Set<Long> userIds = follows.stream()
                .map(isFollowing ? Follow::getFolloweeId : Follow::getFollowerId)
                .collect(Collectors.toSet());
        if (userIds.isEmpty()) return List.of();
        List<User> users = userMapper.selectBatchIds(userIds);
        return users.stream().map(u -> {
            Map<String, Object> m = new HashMap<>();
            m.put("id", u.getId()); m.put("username", u.getUsername()); m.put("avatar", u.getAvatar());
            return m;
        }).collect(Collectors.toList());
    }
}
