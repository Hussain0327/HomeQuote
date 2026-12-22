package com.hussain.homequote.config;

import org.springframework.cache.annotation.EnableCaching;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.Ordered;

/**
 * Enables caching, with size and expiry set in {@code application.yaml}.
 *
 * <p>The order places caching outside transactions, so entries are evicted only after the commit
 * and a concurrent read cannot put the old state back.
 */
@Configuration
@EnableCaching(order = Ordered.LOWEST_PRECEDENCE - 1)
public class CacheConfig {}
