"""Runs the Java schema SQL in desktop SQLite: upgrade from 1.x, 2.0, 3.0 and 4.x without loss."""
import sqlite3
import subprocess
import sys

classes, schema_v1 = sys.argv[1], sys.argv[2]


def java(*mode):
    return subprocess.check_output(["java", "-cp", classes, "SchemaDump", *mode], text=True,
                                   stderr=subprocess.DEVNULL).splitlines()


def shape(db):
    tables = [r[0] for r in db.execute(
        "SELECT name FROM sqlite_master WHERE type IN ('table','index') "
        "AND name NOT LIKE 'sqlite_%' ORDER BY name")]
    return {t: [tuple(c[1:]) for c in db.execute("PRAGMA table_info(%s)" % t)] for t in tables}


created = java("create")
tables = ["child", "avoid", "visit", "medicine", "purchase", "vaccination", "photo"]
columns = {(v, t): c for v, t, c in
           (s.split(" ", 3)[1:] for s in created if s.startswith("--columns"))}
fresh = sqlite3.connect(":memory:")
for statement in created:
    if statement and not statement.startswith("--"):
        fresh.execute(statement)

SEED = """
INSERT INTO child(id,name,dob,gender,blood,height,weight,allergies,history) VALUES(1,'Anu','2020-01-01','Girl','O+','100','16','Nuts','none');
INSERT INTO child(id,name,dob,gender,blood,height,weight,allergies,history) VALUES(2,'Ravi','1950-02-28','Boy','A+','170','70','','');
INSERT INTO child(id,name,dob,gender,blood,height,weight,allergies,history) VALUES(3,'Sam','1990-07-01','Other','Unknown','','','','');
INSERT INTO child(id,name,dob,gender,blood,height,weight,allergies,history) VALUES(4,'Kay','1991-07-01','Not stated','Unknown','','','','');
INSERT INTO avoid VALUES(1,1,'Ibuprofen','rash');
INSERT INTO visit VALUES(1,1,'2026-01-05','City','Dr K','fever','rest');
INSERT INTO medicine(id,visit_id,name,type,dose,frequency,days,notes,bought)
    VALUES(1,1,'Paracetamol','Syrup','5 ml','twice','3','after food',1);
INSERT INTO purchase VALUES(1,1,'2026-01-05','bill');
INSERT INTO vaccination VALUES(1,1,'MMR',1,'2026-01-05','2027-01-05','left arm');
INSERT INTO photo VALUES(1,'prescription',1,'a.jpg');
"""
GENDERS = {"Girl": "Female", "Boy": "Male"}

# Version 1 is app 1.0/1.1; 2 is app 2.0; 3 is app 3.0; 4 is app 4.0/4.1; 5 is 5.0/5.1; 6 is 5.2.
current = max(int(v) for v, _ in columns)


def steps(start, end):
    """The statements that take a database from one version to a later one."""
    if end == current:
        return java("upgrade", str(start))
    whole = java("upgrade", str(start))
    return whole[:len(whole) - len(java("upgrade", str(end)))]


for start in range(1, current):
    old = sqlite3.connect(":memory:")
    old.executescript(open(schema_v1).read())
    for statement in steps(1, start) if start > 1 else []:
        old.execute(statement)
    old.executescript(SEED)
    kept = list(tables)
    if start >= 2:
        old.execute("UPDATE medicine SET purpose='pain'")
        old.execute("INSERT INTO record VALUES(1,1,1,'Scan','x','2026-02-01','d')")
        kept.append("record")
    if start >= 3:
        old.execute("UPDATE child SET gender='Female', relationship='Daughter' WHERE id=1")
        old.execute("UPDATE child SET gender='Male' WHERE id=2")

    if start >= 4:
        old.execute("UPDATE child SET current_medicines='iron' WHERE id=1")
        old.execute("INSERT INTO contact VALUES(9,1,'Mother','456')")
        old.execute("INSERT INTO reminder VALUES(9,1,1,'m','1 ml','08:00','','2026-01-01','2026-02-01')")
        old.execute("INSERT INTO intake VALUES(9,9,'2026-01-02','08:00')")
        kept += ["contact", "reminder", "intake"]

    def rows(table):
        return old.execute("SELECT %s FROM %s ORDER BY id"
                           % (columns[str(start), table], table)).fetchall()

    before = {t: rows(t) for t in kept}
    for statement in java("upgrade", str(start)):
        if statement:
            old.execute(statement)
    if start < 3:
        before["child"] = [r[:3] + (GENDERS.get(r[3], r[3]),) + r[4:] for r in before["child"]]
    for table in kept:
        assert rows(table) == before[table], (start, table)
    if start < 3:
        assert old.execute("SELECT DISTINCT relationship FROM child").fetchall() == [("",)]
    if start < 4:
        assert old.execute("SELECT DISTINCT current_medicines FROM child").fetchall() == [("",)]
    assert old.execute("SELECT DISTINCT tamil_note FROM medicine").fetchall() == [("",)]
    for (version, table), names in columns.items():
        if version == str(current):
            old.execute("SELECT %s FROM %s LIMIT 0" % (names, table))
    assert shape(fresh) == shape(old), "upgraded and new databases differ (from %d)" % start
    old.commit()  # the pragma is ignored inside a transaction
    old.execute("PRAGMA foreign_keys=ON")
    # Existing reminders (from 4.0 on) are not paused after the upgrade; a new one can be.
    if start >= 4:
        assert old.execute("SELECT DISTINCT paused FROM reminder").fetchall() == [(0,)]
    old.execute("INSERT INTO reminder(id,child_id,medicine_id,medicine,dose,times,food,start_date,end_date) "
                "VALUES(1,1,0,'m','1 ml','08:00','','2026-01-01','2026-02-01')")
    assert old.execute("SELECT paused FROM reminder WHERE id=1").fetchone() == (0,)
    old.execute("UPDATE reminder SET paused=1 WHERE id=1")
    assert old.execute("SELECT paused FROM reminder WHERE id=1").fetchone() == (1,)
    old.execute("UPDATE reminder SET paused=0 WHERE id=1")
    old.execute("INSERT INTO intake VALUES(1,1,'2026-01-02','08:00')")
    old.execute("INSERT INTO contact VALUES(1,1,'Father','123')")
    try:
        old.execute("INSERT INTO intake VALUES(2,1,'2026-01-02','08:00')")
        raise AssertionError("a dose was recorded twice")
    except sqlite3.IntegrityError:
        pass
    old.execute("DELETE FROM child WHERE id=1")
    for table in ("record", "reminder", "intake", "contact"):
        assert old.execute("SELECT count(*) FROM %s" % table).fetchone() == (0,), table
    assert old.execute("PRAGMA integrity_check").fetchone() == ("ok",)

print("migration test passed (from versions 1 to %d, SQLite %s)"
      % (current - 1, sqlite3.sqlite_version))
