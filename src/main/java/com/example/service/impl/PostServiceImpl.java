package com.example.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.example.common.BusinessException;
import com.example.dto.PostCreateDTO;
import com.example.entity.*;
import com.example.mapper.*;
import com.example.service.PostService;
import com.example.vo.PostVO;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.stream.Collectors;

@Service
public class PostServiceImpl implements PostService {

    @Autowired private PostMapper postMapper;
    @Autowired private PostLikeMapper postLikeMapper;
    @Autowired private UserMapper userMapper;
    @Autowired private MerchantMapper merchantMapper;

    @Override
    public PostVO create(PostCreateDTO dto, Long userId) {
        Post post = new Post();
        post.setUserId(userId);
        post.setTitle(dto.getTitle());
        post.setContent(dto.getContent());
        post.setMerchantId(dto.getMerchantId());
        post.setCoverImage(dto.getCoverImage());
        post.setImages(dto.getImages());
        post.setViewCount(0);
        post.setLikeCount(0);
        post.setStatus(1);
        postMapper.insert(post);
        return buildVO(post, userId);
    }

    @Override
    public Page<PostVO> feed(int page, int size, Long currentUserId, Long filterUserId, String keyword) {
        var wrapper = new LambdaQueryWrapper<Post>()
                .eq(Post::getStatus, 1)
                .orderByDesc(Post::getCreatedAt);
        if (filterUserId != null) wrapper.eq(Post::getUserId, filterUserId);
        if (keyword != null && !keyword.isBlank()) {
            String kw = keyword.trim();
            wrapper.and(w -> w.like(Post::getTitle, kw).or().like(Post::getContent, kw));
        }

        Page<Post> postPage = postMapper.selectPage(new Page<>(page, size), wrapper);

        Page<PostVO> voPage = new Page<>(page, size, postPage.getTotal());
        voPage.setRecords(postPage.getRecords().stream()
                .map(p -> buildVO(p, currentUserId))
                .collect(Collectors.toList()));
        return voPage;
    }

    @Override
    public PostVO getDetail(Long id, Long userId) {
        Post post = postMapper.selectById(id);
        if (post == null || post.getStatus() != 1) throw new BusinessException("笔记不存在");
        // 浏览量 +1
        post.setViewCount(post.getViewCount() + 1);
        postMapper.updateById(post);
        return buildVO(post, userId);
    }

    @Override
    public Page<PostVO> listMyPosts(Long userId, int page, int size) {
        Page<Post> postPage = postMapper.selectPage(
                new Page<>(page, size),
                new LambdaQueryWrapper<Post>()
                        .eq(Post::getUserId, userId)
                        .orderByDesc(Post::getCreatedAt));

        Page<PostVO> voPage = new Page<>(page, size, postPage.getTotal());
        voPage.setRecords(postPage.getRecords().stream()
                .map(p -> buildVO(p, userId))
                .collect(Collectors.toList()));
        return voPage;
    }

    @Override
    @Transactional
    public boolean toggleLike(Long postId, Long userId) {
        PostLike exist = postLikeMapper.selectOne(new LambdaQueryWrapper<PostLike>()
                .eq(PostLike::getUserId, userId).eq(PostLike::getPostId, postId));

        Post post = postMapper.selectById(postId);
        if (post == null) throw new BusinessException("笔记不存在");

        if (exist != null) {
            postLikeMapper.deleteById(exist.getId());
            post.setLikeCount(Math.max(0, post.getLikeCount() - 1));
            postMapper.updateById(post);
            return false;
        } else {
            PostLike like = new PostLike();
            like.setUserId(userId);
            like.setPostId(postId);
            postLikeMapper.insert(like);
            post.setLikeCount(post.getLikeCount() + 1);
            postMapper.updateById(post);
            return true;
        }
    }

    @Override
    public void delete(Long postId, Long userId) {
        Post post = postMapper.selectById(postId);
        if (post == null) throw new BusinessException("笔记不存在");
        if (!post.getUserId().equals(userId)) throw new BusinessException(403, "无权删除");
        postMapper.deleteById(postId);
    }

    private PostVO buildVO(Post p, Long currentUserId) {
        String userName = "匿名", userAvatar = null;
        User u = userMapper.selectById(p.getUserId());
        if (u != null) {
            userName = u.getUsername();
            userAvatar = u.getAvatar();
        }

        String merchantName = null;
        if (p.getMerchantId() != null) {
            Merchant m = merchantMapper.selectById(p.getMerchantId());
            if (m != null) merchantName = m.getName();
        }

        Boolean liked = false;
        if (currentUserId != null) {
            liked = postLikeMapper.selectCount(new LambdaQueryWrapper<PostLike>()
                    .eq(PostLike::getUserId, currentUserId)
                    .eq(PostLike::getPostId, p.getId())) > 0;
        }

        return PostVO.builder()
                .id(p.getId()).userId(p.getUserId()).userName(userName).userAvatar(userAvatar)
                .merchantId(p.getMerchantId()).merchantName(merchantName)
                .title(p.getTitle()).content(p.getContent())
                .coverImage(p.getCoverImage()).images(p.getImages())
                .viewCount(p.getViewCount()).likeCount(p.getLikeCount()).liked(liked)
                .createdAt(p.getCreatedAt())
                .build();
    }
}
