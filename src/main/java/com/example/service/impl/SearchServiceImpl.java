package com.example.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.example.entity.*;
import com.example.mapper.*;
import com.example.service.SearchService;
import com.example.vo.SearchKeywordVO;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.util.*;
import java.util.stream.Collectors;

@Service
public class SearchServiceImpl implements SearchService {

    @Autowired private SearchKeywordMapper searchKeywordMapper;
    @Autowired private MerchantMapper merchantMapper;
    @Autowired private PostMapper postMapper;
    @Autowired private UserMapper userMapper;

    @Override
    public List<SearchKeywordVO> getHotKeywords(int limit) {
        return searchKeywordMapper.selectList(
                new LambdaQueryWrapper<SearchKeyword>()
                        .orderByDesc(SearchKeyword::getSearchCount)
                        .last("LIMIT " + limit))
                .stream().map(k -> SearchKeywordVO.builder()
                        .keyword(k.getKeyword()).searchCount(k.getSearchCount()).build())
                .collect(Collectors.toList());
    }

    @Override
    public void recordSearch(String keyword) {
        if (keyword == null || keyword.isBlank()) return;
        LambdaUpdateWrapper<SearchKeyword> w = new LambdaUpdateWrapper<>();
        w.setSql("search_count = search_count + 1").eq(SearchKeyword::getKeyword, keyword);
        if (searchKeywordMapper.update(null, w) == 0) {
            SearchKeyword kw = new SearchKeyword();
            kw.setKeyword(keyword); kw.setSearchCount(1);
            searchKeywordMapper.insert(kw);
        }
    }

    @Override
    public Map<String, Object> searchAll(String keyword, int page, int size) {
        String kw = "%" + keyword + "%";

        // 搜商户（已通过）
        List<Map<String, Object>> merchants = merchantMapper.selectList(
                new LambdaQueryWrapper<Merchant>()
                        .eq(Merchant::getStatus, 1)
                        .and(w -> w.like(Merchant::getName, keyword).or().like(Merchant::getAddress, keyword))
                        .last("LIMIT " + (size / 2)))
                .stream().map(m -> {
                    Map<String, Object> r = new HashMap<>();
                    r.put("type", "merchant"); r.put("id", m.getId());
                    r.put("title", m.getName()); r.put("desc", m.getAddress());
                    r.put("cover", m.getCoverImage());
                    return r;
                }).collect(Collectors.toList());

        // 搜笔记
        List<Map<String, Object>> posts = postMapper.selectList(
                new LambdaQueryWrapper<Post>()
                        .eq(Post::getStatus, 1)
                        .and(w -> w.like(Post::getTitle, keyword).or().like(Post::getContent, keyword))
                        .last("LIMIT " + (size / 2)))
                .stream().map(p -> {
                    Map<String, Object> r = new HashMap<>();
                    r.put("type", "post"); r.put("id", p.getId());
                    r.put("title", p.getTitle()); r.put("desc", p.getContent());
                    r.put("cover", p.getCoverImage()); r.put("userId", p.getUserId());
                    return r;
                }).collect(Collectors.toList());

        // 搜用户
        List<Map<String, Object>> users = userMapper.selectList(
                new LambdaQueryWrapper<User>()
                        .like(User::getUsername, keyword)
                        .last("LIMIT " + (size / 2)))
                .stream().map(u -> {
                    Map<String, Object> r = new HashMap<>();
                    r.put("type", "user"); r.put("id", u.getId());
                    r.put("title", u.getUsername());
                    r.put("desc", u.getPhone().replaceAll("(\\d{3})\\d{4}(\\d{4})", "$1****$2"));
                    r.put("cover", u.getAvatar());
                    return r;
                }).collect(Collectors.toList());

        // 合并所有结果
        List<Map<String, Object>> all = new ArrayList<>();
        all.addAll(merchants); all.addAll(posts); all.addAll(users);

        Map<String, Object> result = new HashMap<>();
        result.put("merchants", merchants);
        result.put("posts", posts);
        result.put("users", users);
        result.put("all", all);
        result.put("total", all.size());
        return result;
    }
}
