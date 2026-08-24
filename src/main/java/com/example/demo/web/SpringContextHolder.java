package com.example.demo.web;

import org.springframework.context.ApplicationContext;
import org.springframework.context.ApplicationContextAware;
import org.springframework.stereotype.Component;

// Captures the Spring ApplicationContext at startup so CDI producers (see SpringServiceProducer)
// can look up Spring-managed services on demand. Needed because Weld instantiates @Named beans
// directly and never runs them through Spring's bean post-processors, so a plain @Autowired
// field on a CDI-managed bean is never populated - only @Inject (a real CDI injection point)
// resolves for such beans, and only for types CDI actually knows how to produce.
@Component
public class SpringContextHolder implements ApplicationContextAware {

    private static ApplicationContext applicationContext;

    @Override
    public void setApplicationContext(ApplicationContext context) {
        applicationContext = context;
    }

    public static ApplicationContext getApplicationContext() {
        return applicationContext;
    }
}
