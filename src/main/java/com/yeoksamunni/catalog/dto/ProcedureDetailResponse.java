package com.yeoksamunni.catalog.dto;

import java.util.List;

public record ProcedureDetailResponse(Long id, String name, String category, String pickGroup,
                                      String effect, String durationText, String sessionsText,
                                      String downtimeText, Integer priceMin, Integer priceMax,
                                      List<PriceRow> prices) {

    public static ProcedureDetailResponse of(ProcedureRow row, List<PriceRow> prices) {
        return new ProcedureDetailResponse(row.getId(), row.getName(), row.getCategory(), row.getPickGroup(),
                row.getEffect(), row.getDurationText(), row.getSessionsText(), row.getDowntimeText(),
                row.getPriceMin(), row.getPriceMax(), prices);
    }
}
