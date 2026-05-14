package com.example.vo;

import lombok.Builder;
import lombok.Data;

import java.time.LocalDateTime;

@Data
@Builder
public class PostVO {

    private Long id;
    private Long userId;
    private String userName;
    private String userAvatar;
    private Long merchantId;
    private String merchantName;
    private String title;
    private String content;
    private String coverImage;
    private String images;
    private Integer viewCount;
    private Integer likeCount;
    private Boolean liked;
    private LocalDateTime createdAt;
}
