import com.tsi.kidsmed.logic.Schema;

/** Prints the schema SQL so that migration_test.py can run it in desktop SQLite. */
public class SchemaDump {
    public static void main(String[] args) {
        System.out.println(String.join("\n",
                args[0].equals("create")
                        ? Schema.create() : Schema.upgrade(Integer.parseInt(args[1]))));
        if (args[0].equals("create")) {
            for (int version = 1; version <= Schema.VERSION; version++) {
                for (String[] table : Schema.tables(version)) {
                    System.out.println("--columns " + version + " " + table[0] + " " + table[1]);
                }
            }
        }
    }
}
