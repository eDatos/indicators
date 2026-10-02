package es.gobcan.istac.indicators.rest.types;

import java.io.Serializable;

public class MetadataAttributeDimensionType implements Serializable {

    private static final long              serialVersionUID = 1L;

    private IndicatorDataDimensionTypeEnum dimensionId      = null;

    public IndicatorDataDimensionTypeEnum getDimensionId() {
        return dimensionId;
    }

    public void setDimensionId(IndicatorDataDimensionTypeEnum dimensionId) {
        this.dimensionId = dimensionId;
    }

}
