package com.java6.datn.Controller;

import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

@Controller
public class BlogController {
    @GetMapping("/blog")
    public String blog() {
        return "/blog";
    }


        @GetMapping("/contact")
        public String contact() {
            return "/contact";
        }
}

