package com.zhikang.common;

import com.baomidou.mybatisplus.core.metadata.IPage;
import lombok.Data;

import java.util.List;

/**
 * 分页返回封装。
 *
 * <p>MyBatis-Plus 的 IPage 字段名叫 records/total/size/current/pages，
 * 直接返回会带一堆前端用不上的字段，这里收窄成干净的五个。
 */
@Data
public class PageResult<T> {

    /** 当前页数据 */
    private List<T> records;

    /** 总条数 */
    private Long total;

    /** 每页条数 */
    private Long size;

    /** 当前页码 */
    private Long current;

    /** 总页数 */
    private Long pages;

    public static <T> PageResult<T> of(IPage<T> page) {
        PageResult<T> r = new PageResult<>();
        r.setRecords(page.getRecords());
        r.setTotal(page.getTotal());
        r.setSize(page.getSize());
        r.setCurrent(page.getCurrent());
        r.setPages(page.getPages());
        return r;
    }

    /** 手动构造（用于自己写的联表查询） */
    public static <T> PageResult<T> of(List<T> records, Long total, Long current, Long size) {
        PageResult<T> r = new PageResult<>();
        r.setRecords(records);
        r.setTotal(total);
        r.setCurrent(current);
        r.setSize(size);
        r.setPages(size == null || size == 0 ? 0L : (total + size - 1) / size);
        return r;
    }
}
