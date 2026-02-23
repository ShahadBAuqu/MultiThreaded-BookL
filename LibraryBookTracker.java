import java.io.*;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.*;

public class LibraryBookTracker {
   
    private static List<Book> allBooks = Collections.synchronizedList(new ArrayList<>());
    private static int validRecords = 0;
    private static int errorCount = 0;
    private static int searchResultsCount = 0;
    private static int booksAddedCount = 0;

    public static void main(String[] args) {
        try {
            if (args.length < 2) {
                throw new InsufficientArgumentsException("Fewer than two command-line arguments.");
            }

            String fileName = args[0];
            String operation = args[1];

            if (!fileName.endsWith(".txt")) {
                throw new InvalidFileNameException("First argument does not end with .txt.");
            }

            // --- Thread 1: FileReader ---
            Thread fileThread = new Thread(() -> {
                File file = new File(fileName);
                try {
                    if (!file.exists()) file.createNewFile();
                    try (Scanner scanner = new Scanner(file)) {
                        while (scanner.hasNextLine()) {
                            String line = scanner.nextLine();
                            if (line.trim().isEmpty()) continue;
                            try {
                                Book b = parseBook(line);
                                allBooks.add(b);
                                validRecords++;
                            } catch (Exception e) {
                                logError(line, e);
                                errorCount++;
                            }
                        }
                    }
                } catch (IOException e) {
                    logError("File IO", e);
                }
            });

            // --- Thread 2: OperationAnalyzer ---
            Thread opThread = new Thread(() -> {
                try {
                    List<Book> results = new ArrayList<>();
                    if (operation.contains(":")) {
                        addNewBook(fileName, allBooks, operation);
                        booksAddedCount = 1;
                    } else if (operation.length() == 13 && operation.matches("\\d+")) {
                        for (Book b : allBooks) {
                            if (b.getIsbn().equals(operation)) results.add(b);
                        }
                        if (results.size() > 1) throw new DuplicateISBNException("Duplicate ISBN found.");
                        printBooks(results);
                        searchResultsCount = results.size();
                    } else {
                        for (Book b : allBooks) {
                            if (b.getTitle().toLowerCase().contains(operation.toLowerCase())) {
                                results.add(b);
                            }
                        }
                        printBooks(results);
                        searchResultsCount = results.size();
                    }
                } catch (Exception e) {
                    System.err.println("Error: " + e.getMessage());
                    logError(operation, e);
                }
            });

    
            fileThread.start();
            try {
                fileThread.join();
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }

    
            opThread.start();
            try {
                opThread.join();
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }

         
            System.out.println("\n--- Statistics ---");
            System.out.println("Number of valid records processed: " + validRecords);
            System.out.println("Number of search results: " + searchResultsCount);
            System.out.println("Number of books added: " + booksAddedCount);
            System.out.println("Number of errors encountered: " + errorCount);

        } catch (Exception e) {
            System.err.println("Main Error: " + e.getMessage());
        } finally {
            System.out.println("\nThank you for using the Library Book Tracker.");
        }
    } 


    
    private static Book parseBook(String line) throws MalformedBookEntryException {
        String[] parts = line.split(":");
        if (parts.length != 4) throw new MalformedBookEntryException("Invalid format.");
        String title = parts[0].trim();
        String author = parts[1].trim();
        String isbn = parts[2].trim();
        int copies = Integer.parseInt(parts[3].trim());
        return new Book(title, author, isbn, copies);
    }

    private static void addNewBook(String fileName, List<Book> currentBooks, String data) throws Exception {
        Book newBook = parseBook(data);
        currentBooks.add(newBook);
        currentBooks.sort((b1, b2) -> b1.getTitle().compareToIgnoreCase(b2.getTitle()));
        try (PrintWriter writer = new PrintWriter(new FileWriter(fileName))) {
            for (Book b : currentBooks) {
                writer.println(b.getTitle() + ":" + b.getAuthor() + ":" + b.getIsbn() + ":" + b.getCopies());
            }
        }
        System.out.println("New book record added.");
    }

    private static void printBooks(List<Book> books) {
        if (books.isEmpty()) { System.out.println("No matching books found."); return; }
        System.out.printf("%-30s %-20s %-15s %5s%n", "Title", "Author", "ISBN", "Copies");
        for (Book b : books) {
            System.out.printf("%-30s %-20s %-15s %5d%n", b.getTitle(), b.getAuthor(), b.getIsbn(), b.getCopies());
        }
    }

    private static void logError(String offendingText, Exception e) {
        try (PrintWriter out = new PrintWriter(new BufferedWriter(new FileWriter("errors.log", true)))) {
            String timestamp = LocalDateTime.now().format(DateTimeFormatter.ISO_LOCAL_DATE_TIME);
            out.printf("[%s] INVALID: \"%s\" - %s%n", timestamp, offendingText, e.getMessage());
        } catch (IOException ioEx) {}
    }
}