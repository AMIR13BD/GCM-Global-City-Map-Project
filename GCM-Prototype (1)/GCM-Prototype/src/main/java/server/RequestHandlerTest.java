package server;

import common.protocol.GetCityMapsPayload;
import common.protocol.Request;
import common.protocol.RequestType;
import common.protocol.UpdateCityPricePayload;

public class RequestHandlerTest {

    public static void main(String[] args) {
        RequestHandler h = new RequestHandler();

        System.out.println("---- GET_CITIES ----");
        System.out.println(h.handle(new Request(RequestType.GET_CITIES, null)));

        System.out.println("---- GET_CITY_MAPS(cityId=1) ----");
        System.out.println(h.handle(new Request(RequestType.GET_CITY_MAPS, new GetCityMapsPayload(1))));

        System.out.println("---- UPDATE_CITY_PRICE(cityId=1,newPrice=55.55) ----");
        System.out.println(h.handle(new Request(RequestType.UPDATE_CITY_PRICE, new UpdateCityPricePayload(1, 55.55))));
    }
}
