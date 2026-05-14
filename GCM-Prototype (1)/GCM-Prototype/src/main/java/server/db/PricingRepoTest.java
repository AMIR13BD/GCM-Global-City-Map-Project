package server.db;

public class PricingRepoTest {

    public static void main(String[] args) {
        try {
            int cityId = 1;          // choose any existing city id
            double newPrice = 99.99; // choose any positive number

            PricingRepository repo = new PricingRepository();
            boolean ok = repo.updateCityPrice(cityId, newPrice);

            System.out.println("Update result: " + ok);

            // Verify by re-reading cities list
            CityRepository cityRepo = new CityRepository();
            System.out.println(cityRepo.getCities());
        } catch (Exception e) {
            e.printStackTrace();
        }
    }
}
