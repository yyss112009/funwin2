package com.funwindo.controller;

import com.funwindo.config.FunWindoProperties;
import com.funwindo.domain.enums.CategoryStatus;
import com.funwindo.repository.CategoryRepository;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.ModelAttribute;

@ControllerAdvice
public class GlobalModelAdvice {

    private final FunWindoProperties properties;
    private final CategoryRepository categoryRepository;

    public GlobalModelAdvice(FunWindoProperties properties, CategoryRepository categoryRepository) {
        this.properties = properties;
        this.categoryRepository = categoryRepository;
    }

    @ModelAttribute("brandProps")
    public FunWindoProperties brandProps() {
        return properties;
    }

    @ModelAttribute("navCategories")
    public Object navCategories() {
        return categoryRepository.findAllByOrderByDisplayOrderAsc().stream()
                .filter(c -> c.getStatus() != CategoryStatus.INACTIVE)
                .toList();
    }
}
