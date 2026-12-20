package com.postponementsystem.security;

import org.springframework.context.ApplicationContext;
import org.springframework.context.ApplicationContextAware;
import org.springframework.expression.EvaluationContext;
import org.springframework.expression.ExpressionParser;
import org.springframework.security.access.expression.SecurityExpressionHandler;
import org.springframework.security.core.Authentication;
import org.springframework.security.web.FilterInvocation;
import org.springframework.security.web.access.expression.DefaultHttpSecurityExpressionHandler;
import org.springframework.security.web.access.intercept.RequestAuthorizationContext;

public class JspSecurityExpressionHandler
		implements SecurityExpressionHandler<FilterInvocation>, ApplicationContextAware {

	private final DefaultHttpSecurityExpressionHandler delegate = new DefaultHttpSecurityExpressionHandler();

	@Override
	public ExpressionParser getExpressionParser() {
		return delegate.getExpressionParser();
	}

	@Override
	public EvaluationContext createEvaluationContext(Authentication authentication, FilterInvocation invocation) {
		return delegate.createEvaluationContext(authentication, new RequestAuthorizationContext(invocation.getRequest()));
	}

	@Override
	public void setApplicationContext(ApplicationContext applicationContext) {
		delegate.setApplicationContext(applicationContext);
	}
}
