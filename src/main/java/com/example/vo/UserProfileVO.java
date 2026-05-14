package com.example.vo;

import lombok.Builder;
import lombok.Data;

@Data
@Builder
public class UserProfileVO {

    private Long id;
    private String username;
    private String avatar;
    private String phone;
    private Integer role;
    private Integer postCount;
    private Integer reviewCount;
    private Integer likeCount;
    private Integer followerCount;
    private Integer followingCount;
    private Boolean followed;
}
