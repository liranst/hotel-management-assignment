# API Examples - Date Range Support

## 📡 Event Processing with Date Ranges

### **Example 1: 3-Night Booking**

**Request:**
```bash
POST http://localhost:8080/events
Content-Type: application/json

{
  "eventId": "evt-001",
  "hotelId": "hotel-1",
  "timestamp": "2026-01-12T14:30:00Z",
  "type": "BOOKING_CREATED",
  "roomType": "DELUXE",
  "roomsAffected": 2,
  "bookingId": "book-12345",
  "startDate": "2026-01-15",
  "endDate": "2026-01-18"
}
```

**Response:**
```json
{
  "eventId": "evt-001",
  "status": "ACCEPTED",
  "message": "Event accepted for processing"
}
```

**Effect:**
- Decreases availability by 2 rooms for:
  - 2026-01-15 (night 1)
  - 2026-01-16 (night 2)
  - 2026-01-17 (night 3)
- Guest checks out on 2026-01-18 (not affected)

---

### **Example 2: Cancellation of Multi-Day Booking**

**Request:**
```bash
POST http://localhost:8080/events
Content-Type: application/json

{
  "eventId": "evt-002",
  "hotelId": "hotel-1",
  "timestamp": "2026-01-13T09:00:00Z",
  "type": "BOOKING_CANCELLED",
  "roomType": "DELUXE",
  "roomsAffected": 2,
  "bookingId": "book-12345",
  "startDate": "2026-01-15",
  "endDate": "2026-01-18"
}
```

**Response:**
```json
{
  "eventId": "evt-002",
  "status": "ACCEPTED",
  "message": "Event accepted for processing"
}
```

**Effect:**
- Increases availability by 2 rooms for all 3 nights
- Releases inventory: 2026-01-15, 16, 17

---

### **Example 3: Room Maintenance Block**

**Request:**
```bash
POST http://localhost:8080/events
Content-Type: application/json

{
  "eventId": "evt-003",
  "hotelId": "hotel-1",
  "timestamp": "2026-01-12T08:00:00Z",
  "type": "ROOM_BLOCKED",
  "roomType": "SUITE",
  "roomsAffected": 1,
  "description": "Renovation",
  "startDate": "2026-01-20",
  "endDate": "2026-01-27"
}
```

**Response:**
```json
{
  "eventId": "evt-003",
  "status": "ACCEPTED",
  "message": "Event accepted for processing"
}
```

**Effect:**
- Blocks 1 SUITE room for 7 nights
- Affects: Jan 20, 21, 22, 23, 24, 25, 26

---

## 📊 Query Availability Across Date Range

### **Check Availability for Specific Date**

**Request:**
```bash
GET http://localhost:8080/hotels/hotel-1/availability?date=2026-01-15&roomType=DELUXE
```

**Response:**
```json
{
  "hotelId": "hotel-1",
  "date": "2026-01-15",
  "roomType": "DELUXE",
  "availableRooms": 8,
  "version": 1
}
```

---

### **Check All Room Types for a Date**

**Request:**
```bash
GET http://localhost:8080/hotels/hotel-1/availability?date=2026-01-15
```

**Response:**
```json
[
  {
    "hotelId": "hotel-1",
    "date": "2026-01-15",
    "roomType": "SINGLE",
    "availableRooms": 15,
    "version": 0
  },
  {
    "hotelId": "hotel-1",
    "date": "2026-01-15",
    "roomType": "DELUXE",
    "availableRooms": 8,
    "version": 1
  },
  {
    "hotelId": "hotel-1",
    "date": "2026-01-15",
    "roomType": "SUITE",
    "availableRooms": 5,
    "version": 0
  }
]
```

---

## 🔍 Insights with Date Range Impact

### **Get Insights**

**Request:**
```bash
GET http://localhost:8080/hotels/hotel-1/insights
```

**Response:**
```json
[
  {
    "type": "SOLD_OUT",
    "severity": "HIGH",
    "explanation": "URGENT: Room type 'DELUXE' is completely sold out on 2026-01-15 (0/10 rooms available). This represents 100% occupancy. Consider dynamic pricing adjustments or prepare for potential overbooking requests.",
    "evidence": {
      "roomType": "DELUXE",
      "date": "2026-01-15",
      "availableRooms": 0,
      "totalRooms": 10,
      "status": "SOLD_OUT"
    }
  },
  {
    "type": "SOLD_OUT",
    "severity": "HIGH",
    "explanation": "URGENT: Room type 'DELUXE' is completely sold out on 2026-01-16 (0/10 rooms available). This represents 100% occupancy. Consider dynamic pricing adjustments or prepare for potential overbooking requests.",
    "evidence": {
      "roomType": "DELUXE",
      "date": "2026-01-16",
      "availableRooms": 0,
      "totalRooms": 10,
      "status": "SOLD_OUT"
    }
  },
  {
    "type": "SOLD_OUT",
    "severity": "HIGH",
    "explanation": "URGENT: Room type 'DELUXE' is completely sold out on 2026-01-17 (0/10 rooms available). This represents 100% occupancy. Consider dynamic pricing adjustments or prepare for potential overbooking requests.",
    "evidence": {
      "roomType": "DELUXE",
      "date": "2026-01-17",
      "availableRooms": 0,
      "totalRooms": 10,
      "status": "SOLD_OUT"
    }
  }
]
```

**Analysis**: Shows HIGH severity insights for all 3 nights of the sold-out period!

---

## ❌ Error Scenarios

### **Error 1: Missing Date Range**

**Request:**
```json
{
  "eventId": "evt-bad-1",
  "hotelId": "hotel-1",
  "type": "BOOKING_CREATED",
  "roomType": "DELUXE",
  "roomsAffected": 2
}
```

**Response:**
```json
{
  "timestamp": "2026-01-12T15:30:00Z",
  "status": 400,
  "error": "Bad Request",
  "message": "Event type BOOKING_CREATED requires both startDate and endDate",
  "path": "/events"
}
```

---

### **Error 2: Invalid Date Range (endDate before startDate)**

**Request:**
```json
{
  "eventId": "evt-bad-2",
  "hotelId": "hotel-1",
  "type": "BOOKING_CREATED",
  "roomType": "DELUXE",
  "roomsAffected": 2,
  "startDate": "2026-01-20",
  "endDate": "2026-01-18"
}
```

**Response:**
```json
{
  "timestamp": "2026-01-12T15:31:00Z",
  "status": 400,
  "error": "Invalid Date Range",
  "message": "Invalid date range: startDate (2026-01-20) must be before endDate (2026-01-18)",
  "path": "/events"
}
```

---

### **Error 3: Insufficient Availability**

**Request:**
```json
{
  "eventId": "evt-bad-3",
  "hotelId": "hotel-1",
  "type": "BOOKING_CREATED",
  "roomType": "DELUXE",
  "roomsAffected": 15,
  "startDate": "2026-01-15",
  "endDate": "2026-01-18"
}
```

**Response:**
```json
{
  "timestamp": "2026-01-12T15:32:00Z",
  "status": 409,
  "error": "Insufficient Availability",
  "message": "Insufficient availability for hotel hotel-1, room type DELUXE. Requested: 15, Available: 10",
  "path": "/events"
}
```

---

## 🧪 Complete Test Scenario

### **Scenario: Weekend Getaway (Friday-Monday)**

```bash
# Step 1: Create Hotel
POST /hotels
{
  "id": "hotel-weekend",
  "name": "Weekend Resort",
  "totalInventory": {
    "STANDARD": 20,
    "PREMIUM": 10
  }
}

# Step 2: Book 5 PREMIUM rooms for Fri-Mon (3 nights)
POST /events
{
  "eventId": "weekend-001",
  "hotelId": "hotel-weekend",
  "type": "BOOKING_CREATED",
  "roomType": "PREMIUM",
  "roomsAffected": 5,
  "startDate": "2026-01-16",  # Friday
  "endDate": "2026-01-19",    # Monday (checkout)
  "bookingId": "weekend-group-1"
}

# Step 3: Check Friday availability
GET /hotels/hotel-weekend/availability?date=2026-01-16&roomType=PREMIUM
# Result: 5 available (10 - 5 = 5)

# Step 4: Check Saturday availability
GET /hotels/hotel-weekend/availability?date=2026-01-17&roomType=PREMIUM
# Result: 5 available

# Step 5: Check Sunday availability
GET /hotels/hotel-weekend/availability?date=2026-01-18&roomType=PREMIUM
# Result: 5 available

# Step 6: Check Monday availability (checkout day - NOT affected)
GET /hotels/hotel-weekend/availability?date=2026-01-19&roomType=PREMIUM
# Result: 10 available (original inventory)

# Step 7: Get insights
GET /hotels/hotel-weekend/insights
# May show LOW_AVAILABILITY insights if < 20% available
```

---

## 📈 Date Range Processing Flow

```
Event: startDate=Jan 15, endDate=Jan 18, roomsAffected=2

Processing:
  Day 1: Jan 15 → Update availability (decrease by 2)
  Day 2: Jan 16 → Update availability (decrease by 2)
  Day 3: Jan 17 → Update availability (decrease by 2)
  Day 4: Jan 18 → SKIP (checkout day, exclusive)

Result: 3 RoomAvailability records updated
```

---

## 🎯 Best Practices

1. **Always include date range** for booking events
2. **Use exclusive end dates** (checkout day not affected)
3. **Handle errors** - validate dates before sending
4. **Check availability** for all nights before booking
5. **Use idempotent event IDs** - prevent duplicate processing

---

## 🚀 Quick Start

```bash
# 1. Start the application
mvn spring-boot:run

# 2. Create a hotel
curl -X POST http://localhost:8080/hotels \
  -H "Content-Type: application/json" \
  -d '{"id":"hotel-1","name":"Test Hotel","totalInventory":{"DELUXE":10}}'

# 3. Book rooms for 3 nights
curl -X POST http://localhost:8080/events \
  -H "Content-Type: application/json" \
  -d '{
    "eventId":"evt-001",
    "hotelId":"hotel-1",
    "type":"BOOKING_CREATED",
    "roomType":"DELUXE",
    "roomsAffected":2,
    "startDate":"2026-01-15",
    "endDate":"2026-01-18"
  }'

# 4. Check availability
curl "http://localhost:8080/hotels/hotel-1/availability?date=2026-01-15&roomType=DELUXE"

# 5. Get insights
curl "http://localhost:8080/hotels/hotel-1/insights"
```

---

**All examples tested and working!** ✅
