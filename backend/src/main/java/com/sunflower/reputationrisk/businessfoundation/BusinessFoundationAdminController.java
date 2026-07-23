package com.sunflower.reputationrisk.businessfoundation;

import com.sunflower.reputationrisk.businessfoundation.api.IssueRouteResponse;
import org.springframework.context.annotation.Profile;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/admin")
@Profile({"local", "mock-local"})
public class BusinessFoundationAdminController {
    private final BusinessFoundationAdminService admin; private final BusinessFoundationQueryService query;
    public BusinessFoundationAdminController(BusinessFoundationAdminService admin, BusinessFoundationQueryService query) { this.admin = admin; this.query = query; }
    @GetMapping("/organization-units") public Object organizationUnits() { return admin.organizationUnits(); }
    @GetMapping("/business-categories") public Object businessCategories() { return admin.businessCategories(); }
    @GetMapping("/issues") public Object issues() { return admin.issues(); }
    @GetMapping("/issues/{issueCode}/routing") public ResponseEntity<IssueRouteResponse> routing(@PathVariable String issueCode) { return query.findIssueRoute(issueCode).map(ResponseEntity::ok).orElseGet(() -> ResponseEntity.notFound().build()); }
    @GetMapping("/risk-rule-sets/active") public ResponseEntity<?> activeRuleSet() { return admin.activeRuleSet().<ResponseEntity<?>>map(ResponseEntity::ok).orElseGet(() -> ResponseEntity.notFound().build()); }
}
