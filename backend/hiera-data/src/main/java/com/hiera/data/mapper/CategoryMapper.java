package com.hiera.data.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.hiera.data.entity.Category;
import org.apache.ibatis.annotations.Mapper;

@Mapper
public interface CategoryMapper extends BaseMapper<Category> {
}
