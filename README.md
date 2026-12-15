# HotelHub

HotelHub is a Java console application for managing hotel bookings, simulated
payments, room cleaning and monthly reports. It stores session data in memory
and requires no external database.

## Prerequisites

Install JDK 17 or later and Apache Maven 3.9.x. Set `JAVA_HOME` to the JDK
directory and add the JDK and Maven `bin` directories to `PATH`.

## Build, test and run

From the repository root, run these commands in order.

```sh
mvn clean test
java -cp target/classes com.hotelhub.ui.Main
```

## Main menu

| Option | What you can do |
| --- | --- |
| 1. Receptionist | View rooms, create and pay for bookings, check guests in and out, or cancel bookings. |
| 2. Housekeeping | View pending cleaning tasks and mark rooms as cleaned to make them available again. |
| 3. Manager | Select Standard or Ramadan Offer pricing, choose PayFast or GlobalPay, review the audit log and generate monthly reports. |
| 4. Run acceptance scenarios | Run all 24 scenarios with controlled dates and isolated data. Review the expected and actual results and the pass count. |
| 0. Exit | End the session and discard in-memory changes. Exported reports remain on disk. |

New bookings start as `PENDING`. A successful simulated payment confirms the
booking. For a check-in demonstration, use **the current system date** as the
arrival date and an available room. Check-out marks the room dirty and creates
a cleaning task.

The Receptionist menu supports multi-level Undo and Redo for booking creation,
check-in, check-out and cancellation. A cancellation that issues a positive
refund cannot be undone.

The Manager menu can export a monthly report as a UTF-8 text file named
`report-YYYY-MM.txt` in the working directory.
