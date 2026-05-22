package com.example.service;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.example.dto.PostCreateDTO;
import com.example.vo.PostVO;

public interface PostService {

    /** 发表笔记 */
    PostVO create(PostCreateDTO dto, Long userId);

    /** 笔记流（公开，分页，按 userId 过滤为某人笔记） */
    default Page<PostVO> feed(int page, int size, Long currentUserId, Long filterUserId) {
        return feed(page, size, currentUserId, filterUserId, null);
    }

    /** 笔记流（公开，分页，可按 userId 或关键词过滤） */
    Page<PostVO> feed(int page, int size, Long currentUserId, Long filterUserId, String keyword);

    /** 笔记详情 */
    PostVO getDetail(Long id, Long userId);

    /** 我的笔记 */
    Page<PostVO> listMyPosts(Long userId, int page, int size);

    /** 点赞/取消 */
    boolean toggleLike(Long postId, Long userId);

    /** 删除 */
    void delete(Long postId, Long userId);
}
