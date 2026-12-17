/** A complete ordered list of existing module IDs or existing item-row IDs. */
package com.rev.lms_backend.dto.request;
import java.util.List;
public record ContentOrderRequest(List<String> ids) {}
