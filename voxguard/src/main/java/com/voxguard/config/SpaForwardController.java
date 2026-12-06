package com.voxguard.config;

import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;

/**
 * Forwards React Router client routes to index.html when frontend assets are packaged
 * under src/main/resources/static.
 */
@Controller
public class SpaForwardController {

    @GetMapping({"/calls", "/calls/{id}", "/policies"})
    public String forwardClientRoutes() {
        return "forward:/index.html";
    }
}
