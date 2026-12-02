package demo2.model;
import java.util.List;

import com.fasterxml.jackson.annotation.JsonIgnore;
import com.fasterxml.jackson.annotation.JsonProperty;

public class order {

    private String IdPedido;
    private List<article> articulos;

    public order() {
    }

    public order(String IdPedido, List<article> articulos) {
        this.IdPedido = IdPedido;
        this.articulos = articulos;
    }

    @JsonProperty("id")
    public String getId() {
        return IdPedido;
    }

    @JsonProperty("id")
    public void setId(String IdPedido) {
        this.IdPedido = IdPedido;
    }

    @JsonProperty("articles")
    public List<article> getArticulos() {
        return articulos;
    }

    @JsonProperty("articles")
    public void setArticulos(List<article> articulos) {
        this.articulos = articulos;
    }

    @JsonIgnore
    public double getGrossTotal() {
        double total = 0;

        for (article articulo : articulos) {
            total += articulo.getGrossAmount();
        }

        return total;
    }

    @JsonIgnore
    public double getDiscountedTotal() {
        double total = 0;

        for (article articulo : articulos) {
            total += articulo.getDiscountedAmount();
        }

        return total;
    }

    @Override
    public String toString() {
        return "Order{" +
                "IdPedido='" + IdPedido + '\'' +
                ", articulos=" + articulos +
                '}';
    }
}
