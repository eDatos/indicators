package es.gobcan.istac.indicators.rest.types;

import java.io.Serializable;
import java.util.List;

import org.codehaus.jackson.annotate.JsonPropertyOrder;

@JsonPropertyOrder({"dimension", "total"})
public class MetadataAttributeDimensionsType implements Serializable {

    private static final long                    serialVersionUID = 1L;
    private List<MetadataAttributeDimensionType> dimension        = null;
    private int                                  total            = 0;

    public List<MetadataAttributeDimensionType> getDimension() {
        return dimension;
    }

    public void setDimension(List<MetadataAttributeDimensionType> dimension) {
        this.dimension = dimension;
    }

    public int getTotal() {
        return total;
    }

    public void setTotal(int total) {
        this.total = total;
    }

}
