package com.yks.shop.product;

import com.yks.shop.common.api.BizException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

@Service
public class CategoryService {

    private final CategoryRepository categories;
    private final CategoryAttributeRepository attributes;
    private final ProductRepository products;
    private final ProductAttributeRepository productAttributes;

    public CategoryService(CategoryRepository categories,
                           CategoryAttributeRepository attributes,
                           ProductRepository products,
                           ProductAttributeRepository productAttributes) {
        this.categories = categories;
        this.attributes = attributes;
        this.products = products;
        this.productAttributes = productAttributes;
    }

    public List<CategoryNode> tree() {
        List<Category> all = categories.findByClosedFalseOrderBySortNoAscIdAsc();
        return children(null, all);
    }

    public List<AttributeView> attributesOf(Long categoryId, Integer type) {
        Category current = require(categoryId);
        List<AttributeView> result = new ArrayList<>();
        for (Category node : chain(current)) {
            for (CategoryAttribute attribute : attributes.findByCategoryIdAndClosedFalseOrderBySortNoAscIdAsc(node.getId())) {
                if (type != null && attribute.getAttributeType() != type) {
                    continue;
                }
                result.add(toView(attribute, !node.getId().equals(current.getId())));
            }
        }
        return result;
    }

    public Set<Long> descendantIds(Long categoryId) {
        List<Category> all = categories.findByClosedFalseOrderBySortNoAscIdAsc();
        Set<Long> ids = new HashSet<>();
        ids.add(categoryId);
        boolean grew = true;
        while (grew) {
            grew = false;
            for (Category category : all) {
                if (category.getParentId() != null && ids.contains(category.getParentId()) && ids.add(category.getId())) {
                    grew = true;
                }
            }
        }
        return ids;
    }

    public String path(Long categoryId) {
        if (categoryId == null) {
            return "未分类";
        }
        Category current = categories.findById(categoryId).orElse(null);
        if (current == null) {
            return "未分类";
        }
        List<String> names = new ArrayList<>();
        while (current != null) {
            names.add(0, current.getName());
            current = current.getParentId() == null ? null : categories.findById(current.getParentId()).orElse(null);
        }
        return String.join(" / ", names);
    }

    public List<Category> roots() {
        return categories.findByClosedFalseOrderBySortNoAscIdAsc().stream()
                .filter(item -> item.levelValue() == 1)
                .toList();
    }

    @Transactional
    public Category create(String name, Long parentId, int sortNo) {
        Category category = new Category();
        category.setName(name.trim());
        category.setSortNo(sortNo);
        category.setClosed(false);
        if (parentId == null) {
            category.setCategoryLevel(1);
        } else {
            Category parent = require(parentId);
            if (parent.levelValue() >= 3) {
                throw new BizException("最多三级类目");
            }
            category.setParentId(parent.getId());
            category.setCategoryLevel(parent.levelValue() + 1);
        }
        return categories.save(category);
    }

    @Transactional
    public Category update(Long id, String name, int sortNo) {
        Category category = require(id);
        category.setName(name.trim());
        category.setSortNo(sortNo);
        return category;
    }

    @Transactional
    public void delete(Long id) {
        Category category = require(id);
        boolean hasChild = categories.findByClosedFalseOrderBySortNoAscIdAsc().stream()
                .anyMatch(item -> id.equals(item.getParentId()));
        if (hasChild) {
            throw new BizException("请先删除子类目");
        }
        if (products.existsByCategoryIdAndClosedFalse(id)) {
            throw new BizException("类目下还有商品，不能删除");
        }
        category.setClosed(true);
    }

    @Transactional
    public AttributeView saveAttribute(AttributeSave request) {
        if (request.attributeType() < 1 || request.attributeType() > 3) {
            throw new BizException("属性类型不正确");
        }
        if (request.inputType() < 1 || request.inputType() > 3) {
            throw new BizException("录入方式不正确");
        }
        Category category = require(request.categoryId());
        CategoryAttribute attribute = request.id() == null
                ? new CategoryAttribute()
                : attributes.findById(request.id()).filter(item -> !item.isClosed())
                .orElseThrow(() -> new BizException("属性不存在"));
        if (request.id() != null && !category.getId().equals(attribute.getCategoryId())) {
            throw new BizException("不能修改继承来的属性");
        }
        attribute.setCategoryId(category.getId());
        attribute.setName(request.name().trim());
        attribute.setAttributeType(request.attributeType());
        attribute.setInputType(request.inputType());
        attribute.setRequired(Boolean.TRUE.equals(request.required()));
        attribute.setAllowedValues(request.allowedValues() == null ? "" : request.allowedValues().trim());
        attribute.setSortNo(request.sortNo() == null ? 0 : request.sortNo());
        attribute.setClosed(false);
        attributes.save(attribute);
        return toView(attribute, false);
    }

    @Transactional
    public void deleteAttribute(Long id) {
        CategoryAttribute attribute = attributes.findById(id).filter(item -> !item.isClosed())
                .orElseThrow(() -> new BizException("属性不存在"));
        if (productAttributes.existsByAttributeId(id)) {
            throw new BizException("已有商品使用该属性，不能删除");
        }
        attribute.setClosed(true);
    }

    public Category requireLeaf(Long id) {
        Category category = require(id);
        if (category.levelValue() != 3) {
            throw new BizException("请选择三级类目");
        }
        return category;
    }

    public List<CategoryAttribute> inheritedAttributes(Long categoryId) {
        Category current = require(categoryId);
        List<CategoryAttribute> result = new ArrayList<>();
        for (Category node : chain(current)) {
            result.addAll(attributes.findByCategoryIdAndClosedFalseOrderBySortNoAscIdAsc(node.getId()));
        }
        return result;
    }

    private List<Category> chain(Category leaf) {
        List<Category> chain = new ArrayList<>();
        Category current = leaf;
        while (current != null) {
            chain.add(0, current);
            current = current.getParentId() == null ? null : categories.findById(current.getParentId()).orElse(null);
        }
        return chain;
    }

    private List<CategoryNode> children(Long parentId, List<Category> all) {
        List<CategoryNode> nodes = new ArrayList<>();
        for (Category category : all) {
            boolean match = parentId == null ? category.getParentId() == null : parentId.equals(category.getParentId());
            if (!match || category.levelValue() == 0) {
                continue;
            }
            nodes.add(new CategoryNode(
                    category.getId(),
                    category.getName(),
                    category.levelValue(),
                    category.getSortNo(),
                    category.getParentId(),
                    children(category.getId(), all)
            ));
        }
        return nodes;
    }

    private Category require(Long id) {
        return categories.findById(id).filter(item -> !item.isClosed())
                .orElseThrow(() -> new BizException("类目不存在"));
    }

    private AttributeView toView(CategoryAttribute attribute, boolean inherited) {
        return new AttributeView(
                attribute.getId(),
                attribute.getCategoryId(),
                attribute.getName(),
                attribute.getAttributeType(),
                attribute.getInputType(),
                attribute.isRequired(),
                attribute.getAllowedValues(),
                attribute.getSortNo(),
                inherited
        );
    }

    public record CategoryNode(Long id, String name, int level, int sortNo, Long parentId, List<CategoryNode> children) {
    }

    public record AttributeView(
            Long id,
            Long categoryId,
            String name,
            int attributeType,
            int inputType,
            boolean required,
            String allowedValues,
            int sortNo,
            boolean inherited
    ) {
    }

    public record AttributeSave(
            Long id,
            Long categoryId,
            String name,
            Integer attributeType,
            Integer inputType,
            Boolean required,
            String allowedValues,
            Integer sortNo
    ) {
    }
}
