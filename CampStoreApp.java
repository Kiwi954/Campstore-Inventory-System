import java.io.File;
import java.io.IOException;
import java.io.PrintWriter;
import java.io.StringWriter;
import java.text.SimpleDateFormat;
import java.util.*;
import java.util.stream.Collectors;
import java.util.logging.*;

public class CampStoreApp {

    public static void main(String[] args) {
        // --- Initialize logging (console + logs/campstore.log) ---
        Logging.setup();
        Logging.setGlobalLevel(Level.INFO); // INFO for easier debugging

        Logger log = Logging.getLogger(CampStoreApp.class);
        log.info("Camp Store Application starting...");

        AuthService auth = new AuthService();
        ProductRepository repo = new InMemoryProductRepository();
        InventoryService inventory = new InventoryService(repo);
        Menu menu = new Menu(inventory);

        try (Scanner sc = new Scanner(System.in)) {
            System.out.println("=== S'mores & So Much More! — Camp Store Inventory ===\n");

            // --- LOGIN  ---
            boolean authed = false;
            for (int attempts = 0; attempts < 3 && !authed; attempts++) {
                System.out.print("Username: ");
                String user = sc.nextLine().trim();
                System.out.print("Password: ");
                String pass = sc.nextLine().trim();

                if (auth.login(user, pass)) {
                    authed = true;
                    log.info("Login success for user='" + user + "'");
                    System.out.println("Welcome, " + user + "!\n");
                } else {
                    log.warning("Invalid login attempt for user='" + user + "' (attempt " + (attempts + 1) + ")");
                    System.out.println("Invalid credentials. Try again.\n");
                }
            }
            if (!authed) {
                log.severe("Too many failed login attempts. Exiting.");
                System.out.println("Too many attempts. Exiting.");
                return;
            }

            // --- MAIN MENU ---
            menu.loop(sc);
        } catch (Exception e) {
            log.log(Level.SEVERE, "Unhandled exception in main loop", e);
        }

        log.info("Camp Store Application shutting down...");
    }

    // ------- AUTH -------
    static class AuthService {
        private final Map<String,String> users = Map.of(
            "elise", "elise123",
            "ginger", "ginger123",
            "admin", "admin123"
        );

        private final Logger log = Logging.getLogger(AuthService.class);

        public boolean login(String username, String password) {
            if (username == null || password == null || username.trim().isEmpty()) {
                log.warning("Login attempt with null/empty credentials");
                return false;
            }
            boolean success = users.containsKey(username) && Objects.equals(users.get(username), password);
            if (success) {
                log.info("Successful authentication for user: " + username);
            } else {
                log.warning("Failed authentication attempt for user: " + username);
            }
            return success;
        }
    }

    // ---------------- DOMAIN ----------------
    static class Product {
        private final String sku;        // e.g., "SMR001"
        private final String name;       // e.g., "Graham Crackers"
        private final String category;   // e.g., "Food", "Gear"
        private final double price;      // unit price
        private final int qtyOnHand;     // stock

        public Product(String sku, String name, String category, double price, int qtyOnHand) {
            this.sku = sku;
            this.name = name;
            this.category = category;
            this.price = price;
            this.qtyOnHand = qtyOnHand;
        }

        public String getSku() { return sku; }
        public String getName() { return name; }
        public String getCategory() { return category; }
        public double getPrice() { return price; }
        public int getQtyOnHand() { return qtyOnHand; }

        @Override
        public String toString() {
            return String.format("Product{sku='%s', name='%s', category='%s', price=%.2f, qty=%d}",
                    sku, name, category, price, qtyOnHand);
        }
    }

    // --------- REPOSITORY --------
    interface ProductRepository {
        List<Product> findAll();
        List<Product> searchByName(String nameQuery);
        List<Product> findByCategory(String category);
        Product findBySku(String sku);
        boolean add(Product p); // NEW
    }

    static class InMemoryProductRepository implements ProductRepository {
        private final List<Product> data = new ArrayList<>(List.of(
            new Product("SMR001", "Graham Crackers", "Food", 3.99, 120),
            new Product("SMR002", "Marshmallows Jumbo", "Food", 2.49, 85),
            new Product("SMR003", "Milk Chocolate Bar", "Food", 1.99, 200),
            new Product("SMR004", "Dark Chocolate Bar", "Food", 2.29, 150),
            new Product("SMR005", "S'mores Kit Complete", "Food", 8.99, 30),
            new Product("CAMP10", "Camping Mug (Steel)", "Gear", 9.99, 40),
            new Product("CAMP11", "Insulated Water Bottle", "Gear", 15.99, 35),
            new Product("FIRE01", "Firestarter Cubes (12pk)", "Gear", 5.49, 60),
            new Product("FIRE02", "Waterproof Matches", "Gear", 3.29, 80),
            new Product("LTN001", "LED Lantern Mini", "Gear", 14.95, 25),
            new Product("LTN002", "Solar Camping Light", "Gear", 22.50, 15)
        ));

        @Override public List<Product> findAll() { return new ArrayList<>(data); }

        @Override
        public List<Product> searchByName(String q) {
            if (q == null || q.trim().isEmpty()) return new ArrayList<>();
            String needle = q.toLowerCase().trim();
            return data.stream()
                       .filter(p -> p.getName().toLowerCase().contains(needle))
                       .collect(Collectors.toList());
        }

        @Override
        public List<Product> findByCategory(String category) {
            if (category == null || category.trim().isEmpty()) return new ArrayList<>();
            return data.stream()
                       .filter(p -> p.getCategory().equalsIgnoreCase(category.trim()))
                       .collect(Collectors.toList());
        }

        @Override
        public Product findBySku(String sku) {
            if (sku == null || sku.trim().isEmpty()) return null;
            return data.stream()
                       .filter(p -> p.getSku().equalsIgnoreCase(sku.trim()))
                       .findFirst()
                       .orElse(null);
        }

        @Override
        public synchronized boolean add(Product p) {
            if (p == null) return false;
            if (findBySku(p.getSku()) != null) return false; // duplicate SKU
            return data.add(p);
        }
    }

    // ---------------- SERVICE ----------------
    static class InventoryService {
        private final ProductRepository repo;
        private final Logger log = Logging.getLogger(InventoryService.class);

        public InventoryService(ProductRepository repo) {
            this.repo = repo;
            log.info("InventoryService initialized");
        }

        public List<Product> listAllProducts() {
            List<Product> all = repo.findAll();
            log.info("Listed all products: count=" + all.size());
            return all;
        }

        public List<Product> searchByName(String nameQuery) {
            List<Product> found = repo.searchByName(nameQuery);
            log.info("Search query='" + nameQuery + "', results=" + found.size());
            return found;
        }

        public List<Product> findByCategory(String category) {
            List<Product> found = repo.findByCategory(category);
            log.info("Category search='" + category + "', results=" + found.size());
            return found;
        }

        public Product findBySku(String sku) {
            Product product = repo.findBySku(sku);
            if (product != null) {
                log.info("Found product by SKU '" + sku + "': " + product.getName());
            } else {
                log.info("No product found for SKU: " + sku);
            }
            return product;
        }

        public Set<String> getAvailableCategories() {
            return repo.findAll().stream()
                      .map(Product::getCategory)
                      .collect(Collectors.toSet());
        }

        // NEW: Add product with validation + logging
        public boolean addProduct(String sku, String name, String category, double price, int qty) {
            // Basic validation
            if (sku == null || sku.isBlank() ||
                name == null || name.isBlank() ||
                category == null || category.isBlank() ||
                price < 0 || qty < 0) {
                log.warning("Add product validation failed (sku/name/category required; price>=0; qty>=0)");
                return false;
            }
            if (repo.findBySku(sku) != null) {
                log.warning("Attempt to add duplicate SKU: " + sku);
                return false;
            }
            Product p = new Product(sku.trim(), name.trim(), category.trim(), price, qty);
            boolean added = repo.add(p);
            if (added) {
                log.info("Product added: " + p);
            } else {
                log.warning("Repository refused to add product (unknown reason): " + p);
            }
            return added;
        }
    }

    // ---------- MENU ----------
    static class Menu {
        private final InventoryService inventory;
        private final Logger log = Logging.getLogger(Menu.class);

        public Menu(InventoryService inventory) {
            this.inventory = inventory;
        }

        public void loop(Scanner sc) {
            while (true) {
                System.out.println("\n--- Main Menu ---");
                System.out.println("1) List all products");
                System.out.println("2) Search products by name");
                System.out.println("3) Browse by category");
                System.out.println("4) Find product by SKU");
                System.out.println("5) Show low stock items (< 50)");
                System.out.println("6) Add a new product"); // NEW
                System.out.println("7) Logout / Exit");     // moved
                System.out.print("Choose: ");

                String choice = sc.nextLine().trim();
                switch (choice) {
                    case "1":
                        log.info("Menu: list all products");
                        printTable(inventory.listAllProducts());
                        break;
                    case "2":
                        System.out.print("Enter name or part of name: ");
                        String q = sc.nextLine().trim();
                        if (!q.isEmpty()) {
                            List<Product> results = inventory.searchByName(q);
                            printTable(results);
                        } else {
                            System.out.println("Please enter a search term.");
                        }
                        break;
                    case "3":
                        browseByCategoryMenu(sc);
                        break;
                    case "4":
                        System.out.print("Enter SKU: ");
                        String sku = sc.nextLine().trim();
                        if (!sku.isEmpty()) {
                            Product product = inventory.findBySku(sku);
                            if (product != null) {
                                printTable(List.of(product));
                            } else {
                                System.out.println("No product found with SKU: " + sku);
                            }
                        } else {
                            System.out.println("Please enter a SKU.");
                        }
                        break;
                    case "5":
                        log.info("Menu: show low stock items");
                        List<Product> lowStock = inventory.listAllProducts().stream()
                                .filter(p -> p.getQtyOnHand() < 50)
                                .collect(Collectors.toList());
                        if (lowStock.isEmpty()) {
                            System.out.println("No low stock items found.");
                        } else {
                            System.out.println("\n=== Low Stock Items (< 50) ===");
                            printTable(lowStock);
                        }
                        break;
                    case "6":
                        addNewProductFlow(sc); // NEW
                        break;
                    case "7":
                        log.info("User chose to exit");
                        System.out.println("Goodbye!");
                        return;
                    default:
                        log.warning("Invalid menu option: '" + choice + "'");
                        System.out.println("Invalid option. Try again.");
                }
            }
        }

        private void browseByCategoryMenu(Scanner sc) {
            Set<String> categories = inventory.getAvailableCategories();
            System.out.println("\nAvailable categories:");
            List<String> categoryList = new ArrayList<>(categories);
            Collections.sort(categoryList);

            for (int i = 0; i < categoryList.size(); i++) {
                System.out.println((i + 1) + ") " + categoryList.get(i));
            }
            System.out.print("Choose category (or press Enter to go back): ");

            String choice = sc.nextLine().trim();
            if (choice.isEmpty()) {
                return;
            }

            try {
                int index = Integer.parseInt(choice) - 1;
                if (index >= 0 && index < categoryList.size()) {
                    String selectedCategory = categoryList.get(index);
                    List<Product> products = inventory.findByCategory(selectedCategory);
                    System.out.println("\n=== " + selectedCategory + " Products ===");
                    printTable(products);
                } else {
                    System.out.println("Invalid category selection.");
                }
            } catch (NumberFormatException e) {
                // Try to match by category name
                String matchedCategory = categoryList.stream()
                        .filter(cat -> cat.toLowerCase().contains(choice.toLowerCase()))
                        .findFirst()
                        .orElse(null);

                if (matchedCategory != null) {
                    List<Product> products = inventory.findByCategory(matchedCategory);
                    System.out.println("\n=== " + matchedCategory + " Products ===");
                    printTable(products);
                } else {
                    System.out.println("Category not found: " + choice);
                }
            }
        }

        // NEW: guided flow to add a product
        private void addNewProductFlow(Scanner sc) {
            System.out.println("\n=== Add New Product ===");
            String sku = promptNonEmpty(sc, "SKU (must be unique): ");
            if (inventory.findBySku(sku) != null) {
                System.out.println("A product with SKU '" + sku + "' already exists.");
                return;
            }
            String name = promptNonEmpty(sc, "Name: ");
            System.out.println("Existing categories: " + String.join(", ", new TreeSet<>(inventory.getAvailableCategories())));
            String category = promptNonEmpty(sc, "Category (new or existing): ");
            double price = promptDouble(sc, "Price (>= 0): ", 0.0);
            int qty = promptInt(sc, "Quantity on hand (>= 0): ", 0);

            System.out.printf("%nAbout to add:%n- SKU: %s%n- Name: %s%n- Category: %s%n- Price: $%.2f%n- Qty: %d%n",
                    sku, name, category, price, qty);
            System.out.print("Confirm add? (y/n): ");
            String confirm = sc.nextLine().trim().toLowerCase();

            if (confirm.startsWith("y")) {
                boolean added = inventory.addProduct(sku, name, category, price, qty);
                if (added) {
                    System.out.println("Product added successfully.");
                    log.info("User added product SKU=" + sku);
                } else {
                    System.out.println("Failed to add product (check logs for details).");
                    log.warning("Add product failed for SKU=" + sku);
                }
            } else {
                System.out.println("Add product canceled.");
            }
        }

        private String promptNonEmpty(Scanner sc, String label) {
            while (true) {
                System.out.print(label);
                String s = sc.nextLine().trim();
                if (!s.isEmpty()) return s;
                System.out.println("Value cannot be empty.");
            }
        }

        private double promptDouble(Scanner sc, String label, double min) {
            while (true) {
                System.out.print(label);
                String s = sc.nextLine().trim();
                try {
                    double v = Double.parseDouble(s);
                    if (v >= min) return v;
                } catch (NumberFormatException ignored) {}
                System.out.println("Please enter a valid number >= " + min);
            }
        }

        private int promptInt(Scanner sc, String label, int min) {
            while (true) {
                System.out.print(label);
                String s = sc.nextLine().trim();
                try {
                    int v = Integer.parseInt(s);
                    if (v >= min) return v;
                } catch (NumberFormatException ignored) {}
                System.out.println("Please enter a valid integer >= " + min);
            }
        }

        private void printTable(List<Product> products) {
            if (products.isEmpty()) {
                System.out.println("No products found.");
                return;
            }
            System.out.printf("\n%-8s  %-24s  %-10s  %8s  %8s%n",
                    "SKU", "Name", "Category", "Price", "Qty");
            System.out.println("----------------------------------------------------------------");
            for (Product p : products) {
                System.out.printf("%-8s  %-24s  %-10s  $%7.2f  %8d%n",
                        p.getSku(),
                        truncate(p.getName(), 24),
                        p.getCategory(),
                        p.getPrice(),
                        p.getQtyOnHand());
            }
            System.out.printf("\nTotal items displayed: %d%n", products.size());
        }

        private String truncate(String str, int maxLength) {
            if (str.length() <= maxLength) return str;
            return str.substring(0, maxLength - 3) + "...";
        }
    }

    // ---------- LOGGING (complete and self-contained) ----------
    static final class Logging {
        private static volatile boolean initialized = false;

        private Logging() {}

        /** Call once at startup. */
        public static void setup() {
            initOnce();
        }

        /** Get a class-specific logger anywhere in your code. */
        public static Logger getLogger(Class<?> clazz) {
            initOnce();
            return Logger.getLogger(clazz.getName());
        }

        /** Set the global gate level (e.g., Level.WARNING). */
        public static void setGlobalLevel(Level level) {
            Logger root = Logger.getLogger("");
            root.setLevel(level);
            for (Handler h : root.getHandlers()) {
                h.setLevel(Level.ALL); // handlers stay verbose; logger level gates output
            }
        }

        /** One-time configuration: handlers, formatter, log directory, etc. */
        private static synchronized void initOnce() {
            if (initialized) return;
            try {
                // Reset any prior config so we fully control setup
                LogManager.getLogManager().reset();

                // Ensure logs/ exists
                File dir = new File("logs");
                if (!dir.exists()) {
                    boolean created = dir.mkdirs();
                    if (!created) {
                        System.err.println("Warning: Could not create logs directory");
                    }
                }

                // Root logger: per-class loggers inherit these handlers
                Logger root = Logger.getLogger("");
                root.setLevel(Level.ALL);

                // Console handler (human-readable)
                ConsoleHandler console = new ConsoleHandler();
                console.setLevel(Level.ALL);
                console.setFormatter(new SimpleFormatter());

                // File handler (append) with plain-text lines
                FileHandler file = new FileHandler("logs/campstore.log", true);
                file.setLevel(Level.ALL);
                file.setFormatter(new PlainTextFormatter());

                root.addHandler(console);
                root.addHandler(file);

                initialized = true;
            } catch (IOException ioe) {
                // If logging can't initialize, at least surface the cause
                System.err.println("Failed to initialize logging: " + ioe.getMessage());
                ioe.printStackTrace();
            }
        }

        /** Plain, grep-able log lines for the file output. */
        static class PlainTextFormatter extends java.util.logging.Formatter {
            private static final String PATTERN = "yyyy-MM-dd HH:mm:ss.SSS";
            private final SimpleDateFormat sdf = new SimpleDateFormat(PATTERN);

            @Override
            public String format(LogRecord r) {
                String time = sdf.format(new Date(r.getMillis()));
                String msg  = formatMessage(r);
                StringBuilder sb = new StringBuilder(256)
                    .append(time)
                    .append(" [").append(r.getLevel().getName()).append("]")
                    .append(" ").append(r.getLoggerName())
                    .append(" - ").append(msg)
                    .append(System.lineSeparator());

                if (r.getThrown() != null) {
                    StringWriter sw = new StringWriter();
                    r.getThrown().printStackTrace(new PrintWriter(sw));
                    sb.append(sw).append(System.lineSeparator());
                }
                return sb.toString();
            }

            @Override
            public String formatMessage(LogRecord r) {
                String message = r.getMessage();
                if (message == null) return "";
                Object[] params = r.getParameters();
                if (params != null && params.length > 0) {
                    try {
                        return String.format(message, params);
                    } catch (IllegalFormatException e) {
                        return message + " [Format error: " + e.getMessage() + "]";
                    }
                }
                return message;
            }
        }
    }

}