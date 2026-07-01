package model;
public class Room extends Entity {

    public static final String TYPE_SINGLE = "Single";
    public static final String TYPE_DOUBLE = "Double";
    public static final String TYPE_TRIPLE = "Triple";
    private String  roomId;
    private String  roomNumber;
    private int     floor;
    private String  type;
    private boolean hasAC;
    private boolean hasFood;
    private int     maxCapacity;
    private int     currentOccupancy;
    private double  basePrice;
    private double  acSurcharge;
    private double  foodSurcharge;
    private String  status;
    // Constructors
    public Room() {}
    /** Full constructor  used when loading from DB */
    public Room(String roomId, String roomNumber, int floor, String type,
                boolean hasAC, boolean hasFood, int maxCapacity,
                int currentOccupancy, String status) {
        this(roomId, roomNumber, floor, type, hasAC, hasFood, maxCapacity, currentOccupancy,
            defaultBasePriceForType(type), defaultAcSurcharge(), defaultFoodSurcharge(), status);
    }

    public Room(String roomId, String roomNumber, int floor, String type,
                boolean hasAC, boolean hasFood, int maxCapacity,
                int currentOccupancy, double basePrice, double acSurcharge,
                double foodSurcharge, String status) {
        this.roomId           = roomId;
        this.roomNumber       = roomNumber;
        this.floor            = floor;
        this.type             = normalizeType(type);
        this.hasAC            = hasAC;
        this.hasFood          = hasFood;
        this.maxCapacity      = maxCapacity > 0 ? maxCapacity : capacityForType(type);
        this.currentOccupancy = currentOccupancy;
        this.basePrice        = basePrice;
        this.acSurcharge      = acSurcharge;
        this.foodSurcharge    = foodSurcharge;
        this.status           = status;
    }
    public Room(String roomId, String roomNumber, int floor, String type,
                boolean hasAC, boolean hasFood, int maxCapacity) {
        this(roomId, roomNumber, floor, type, hasAC, hasFood, maxCapacity, 0, "Available");
    }

    public Room(String roomId, String roomNumber, int floor, String type,
                boolean hasAC, boolean hasFood, int maxCapacity,
                double basePrice, double acSurcharge, double foodSurcharge) {
        this(roomId, roomNumber, floor, type, hasAC, hasFood, maxCapacity, 0,
            basePrice, acSurcharge, foodSurcharge, "Available");
    }

    public static int capacityForType(String type) {
        String normalized = normalizeType(type);
        return switch (normalized) {
            case TYPE_SINGLE -> 1;
            case TYPE_DOUBLE -> 2;
            case TYPE_TRIPLE -> 3;
            default -> throw new IllegalArgumentException("Unknown room type: " + type);
        };
    }

    public static double defaultBasePriceForType(String type) {
        String normalized = normalizeType(type);
        return switch (normalized) {
            case TYPE_SINGLE -> 8000.0;
            case TYPE_DOUBLE -> 6000.0;
            case TYPE_TRIPLE -> 4500.0;
            default -> throw new IllegalArgumentException("Unknown room type: " + type);
        };
    }

    public static double defaultAcSurcharge() {
        return 2000.0;
    }

    public static double defaultFoodSurcharge() {
        return 3500.0;
    }
    @Override public String getId() { return roomId; }
    public static String normalizeType(String type) {
        if (type == null) {
            throw new IllegalArgumentException("Room type is required.");
        }
        return switch (type.trim().toLowerCase()) {
            case "single" -> TYPE_SINGLE;
            case "double" -> TYPE_DOUBLE;
            case "triple" -> TYPE_TRIPLE;
            default -> throw new IllegalArgumentException("Unknown room type: " + type);
        };
    }
    public boolean hasVacancy() {
        return currentOccupancy < maxCapacity;
    }

    /** Returns number of free beds */
    public int getAvailableSpots() {
        return maxCapacity - currentOccupancy;
    }
    // Getters
    public String  getRoomId()           { return roomId;           }
    public String  getRoomNumber()       { return roomNumber;       }
    public int     getFloor()            { return floor;            }
    public String  getType()             { return type;             }
    public boolean isHasAC()             { return hasAC;            }
    public boolean isHasFood()           { return hasFood;          }
    public int     getMaxCapacity()      { return maxCapacity;      }
    public int     getCurrentOccupancy() { return currentOccupancy; }
    public double  getBasePrice()        { return basePrice;        }
    public double  getAcSurcharge()      { return acSurcharge;      }
    public double  getFoodSurcharge()    { return foodSurcharge;    }
    public String  getStatus()           { return status;           }
    // Setters
    public void setRoomId(String roomId)                   { this.roomId           = roomId;           }
    public void setRoomNumber(String roomNumber)           { this.roomNumber       = roomNumber;       }
    public void setFloor(int floor)                        { this.floor            = floor;            }
    public void setType(String type)                       {
        this.type = normalizeType(type);
        if (maxCapacity <= 0 || maxCapacity != capacityForType(this.type)) {
            this.maxCapacity = capacityForType(this.type);
        }
    }
    public void setHasAC(boolean hasAC)                    { this.hasAC            = hasAC;            }
    public void setHasFood(boolean hasFood)                { this.hasFood          = hasFood;          }
    public void setMaxCapacity(int maxCapacity)            { this.maxCapacity      = maxCapacity;      }
    public void setCurrentOccupancy(int currentOccupancy) { this.currentOccupancy = currentOccupancy; }
    public void setBasePrice(double basePrice)             { this.basePrice        = basePrice;        }
    public void setAcSurcharge(double acSurcharge)         { this.acSurcharge      = acSurcharge;      }
    public void setFoodSurcharge(double foodSurcharge)     { this.foodSurcharge    = foodSurcharge;    }
    public void setStatus(String status)                   { this.status           = status;           }
    // Utility
    @Override
    public String toString() {
        return "Room{"
             + "roomId='"     + roomId           + '\''
             + ", number='"   + roomNumber        + '\''
             + ", floor="     + floor
             + ", type='"     + type             + '\''
             + ", AC="        + hasAC
             + ", food="      + hasFood
             + ", occupancy=" + currentOccupancy + "/" + maxCapacity
             + ", basePrice=" + basePrice
             + ", acSurcharge=" + acSurcharge
             + ", foodSurcharge=" + foodSurcharge
             + ", status='"   + status           + '\''
             + '}';
    }
}
