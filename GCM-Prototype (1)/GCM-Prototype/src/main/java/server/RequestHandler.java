package server;

import common.dto.CityDTO;
import common.dto.MapDTO;
import common.protocol.*;
import server.db.CityRepository;
import server.db.LoginRepository;
import server.db.MapRepository;
import server.db.PricingRepository;

import java.util.List;

public class RequestHandler {

    private final CityRepository cityRepo = new CityRepository();
    private final MapRepository mapRepo = new MapRepository();
    private final PricingRepository pricingRepo = new PricingRepository();
    private final LoginRepository loginRepo = new LoginRepository();

    public Response handle(Request req) {
        try {
            if (req == null || req.getType() == null) {
                return new Response(false, null, "Invalid request");
            }

            RequestType type = req.getType();

            switch (type) {
                case GET_CITIES: {
                    List<CityDTO> cities = cityRepo.getCities();
                    return new Response(true, cities, null);
                }

                case GET_CITY_MAPS: {
                    GetCityMapsPayload p = (GetCityMapsPayload) req.getPayload();
                    List<MapDTO> maps = mapRepo.getMapsByCity(p.getCityId());
                    return new Response(true, maps, null);
                }

                case UPDATE_CITY_PRICE: {
                    UpdateCityPricePayload p = (UpdateCityPricePayload) req.getPayload();
                    boolean ok = pricingRepo.updateCityPrice(p.getCityId(), p.getNewPrice());
                    return new Response(ok, null, ok ? null : "No row updated");
                }

                case LOGIN: {
                    LoginPayload p = (LoginPayload) req.getPayload();
                    boolean ok = loginRepo.loginUser(p.getEmail(), p.getPassword());
                    return  new Response(ok, null, ok ? "Login success" : "Failed to login");
                }

                default:
                    return new Response(false, null, "Unknown request type: " + type);
            }
        } catch (ClassCastException e) {
            return new Response(false, null, "Bad payload type for request " + req.getType());
        } catch (Exception e) {
            return new Response(false, null, "Server error: " + e.getMessage());
        }
    }
}
