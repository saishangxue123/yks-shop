package com.yks.shop.product;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.stereotype.Component;

import java.util.List;

@Component
public class SpecCodec {

    private static final TypeReference<List<SpecValue>> TYPE = new TypeReference<>() {
    };

    private final ObjectMapper mapper;

    public SpecCodec(ObjectMapper mapper) {
        this.mapper = mapper;
    }

    public String write(List<SpecValue> values) {
        if (values == null || values.isEmpty()) {
            return null;
        }
        try {
            return mapper.writeValueAsString(values);
        } catch (Exception ex) {
            return null;
        }
    }

    public List<SpecValue> read(String json) {
        if (json == null || json.isBlank()) {
            return List.of();
        }
        try {
            return mapper.readValue(json, TYPE);
        } catch (Exception ex) {
            return List.of();
        }
    }

    public String display(List<SpecValue> values, String fallback) {
        if (values == null || values.isEmpty()) {
            return fallback == null ? "" : fallback.trim();
        }
        return String.join(" / ", values.stream().map(SpecValue::value).toList());
    }
}
