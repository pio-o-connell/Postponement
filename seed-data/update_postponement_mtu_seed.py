from pathlib import Path
import re
import xml.etree.ElementTree as ET

ROOT = Path(__file__).resolve().parent
MYSQL = ROOT / "DatabaseSetup-postponement_system_v2.sql"
POSTGRES = ROOT / "DatabaseSetup-postgresql.sql"
XML = ROOT / "src" / "main" / "resources" / "databaseEntries.xml"

# Programme metadata: official MTU programme identifiers and titles.
programmes = [
    ("CR_KCCMP_8", "Certificate in Cloud Computing", 1, "L001"),
    ("CR_KCLCO_8", "Higher Diploma in Cloud Computing", 2, "L002"),
    ("CR_KCLDC_9", "MSc in Cloud Computing", 2, "L003"),
    ("CR_SDAAT_9", "Postgraduate Certificate in Data Science and Analytics", 1, "L001"),
    ("CR_SDAAN_8", "Higher Diploma in Science in Data Science and Analytics", 2, "L002"),
    ("CR_SDAAN_9", "MSc in Data Science and Analytics", 1, "L003"),
]

# (programme, module code, title, programme year, semester number)
# Codes prefixed TEST_ are local demonstration identifiers, not MTU-published codes.
modules = [
    # Certificate in Cloud Computing: published MTU codes and titles.
    ("CR_KCCMP_8", "COMP8062", "Cloud Automation and Orchestration", 1, 1),
    ("CR_KCCMP_8", "COMP8059", "Cloud Infrastructure", 1, 1),
    ("CR_KCCMP_8", "SOFT8021", "Cloud Architecture", 1, 2),
    ("CR_KCCMP_8", "COMP7044", "Systems Scripting", 1, 2),
    ("CR_KCCMP_8", "CYBR9023", "Cloud Security Architecting", 1, 2),

    # Higher Diploma in Cloud Computing: department schedule codes.
    ("CR_KCLCO_8", "SOFT7004", "SOFT7004 - title to verify", 1, 1),
    ("CR_KCLCO_8", "SOFT7006", "SOFT7006 - title to verify", 1, 1),
    ("CR_KCLCO_8", "SOFT7007", "SOFT7007 - title to verify", 1, 1),
    ("CR_KCLCO_8", "DATA8002", "DATA8002 - title to verify", 1, 2),
    ("CR_KCLCO_8", "COMP6029", "COMP6029 - title to verify", 1, 2),
    ("CR_KCLCO_8", "COMP7044", "Systems Scripting", 1, 2),
    ("CR_KCLCO_8", "COMP8038", "Cloud Computing with Python", 2, 1),
    ("CR_KCLCO_8", "COMP8059", "Cloud Infrastructure", 2, 1),
    ("CR_KCLCO_8", "SOFT8021", "Cloud Architecture", 2, 2),
    ("CR_KCLCO_8", "COMP8058", "COMP8058 - title to verify", 2, 2),

    # MSc Cloud Computing: published module titles; TEST_ codes where the public page
    # does not publish a code-to-title mapping. The department schedule gives semester structure.
    ("CR_KCLDC_9", "TEST_CC01", "Virtual Environments", 1, 1),
    ("CR_KCLDC_9", "COMP8062", "Cloud Automation and Orchestration", 1, 1),
    ("CR_KCLDC_9", "TEST_CC02", "Cloud Strategies and Optimisation", 1, 1),
    ("CR_KCLDC_9", "TEST_CC03", "Next Generation Networks", 1, 2),
    ("CR_KCLDC_9", "TEST_CC04", "Research Practice and Ethics", 1, 2),
    ("CR_KCLDC_9", "TEST_CC05", "Cloud Storage Infrastructures", 2, 1),
    ("CR_KCLDC_9", "TEST_CC06", "Research Project", 2, 2),
    ("CR_KCLDC_9", "TEST_CC07", "Distributed Ledger Technologies (elective)", 1, 2),
    ("CR_KCLDC_9", "TEST_CC08", "Malware Investigations (elective)", 1, 2),
    ("CR_KCLDC_9", "TEST_CC09", "Scripting for Cybersecurity (elective)", 1, 2),
    ("CR_KCLDC_9", "TEST_CC10", "Fraud and Anomaly Detection (elective)", 2, 1),
    ("CR_KCLDC_9", "TEST_CC11", "Malware Reverse Engineering (elective)", 2, 1),
    ("CR_KCLDC_9", "TEST_CC12", "Scalable Microservices (elective)", 2, 1),

    # PG Certificate in Data Science and Analytics: published codes and semester allocations.
    ("CR_SDAAT_9", "DATA9009", "Data Science Principles", 1, 1),
    ("CR_SDAAT_9", "STAT8010", "Introduction to R for Data Science", 1, 1),
    ("CR_SDAAT_9", "STAT9012", "Statistics and Probability", 1, 1),
    ("CR_SDAAT_9", "STAT9005", "Time Series Analysis", 1, 2),
    ("CR_SDAAT_9", "STAT9004", "Regression Analysis", 1, 2),
    ("CR_SDAAT_9", "STAT9013", "Data Mining and Statistical Modelling", 1, 2),

    # Higher Diploma Data Science: module titles known, codes are explicitly test identifiers.
    ("CR_SDAAN_8", "TEST_DS01", "Introduction to R for Data Science", 1, 1),
    ("CR_SDAAN_8", "TEST_DS02", "Data Science and Analytics", 1, 1),
    ("CR_SDAAN_8", "TEST_DS03", "Scientific Programming in Python", 1, 1),
    ("CR_SDAAN_8", "TEST_DS04", "Applied Statistics and Probability", 1, 2),
    ("CR_SDAAN_8", "TEST_DS05", "Data Management Systems", 1, 2),
    ("CR_SDAAN_8", "TEST_DS06", "Mathematical Methods and Modelling", 1, 2),
    ("CR_SDAAN_8", "TEST_DS07", "Regression Analysis", 2, 1),
    ("CR_SDAAN_8", "TEST_DS08", "Distributed Data Management", 2, 1),
    ("CR_SDAAN_8", "TEST_DS09", "Data Visualisation and Analytics", 2, 2),
    ("CR_SDAAN_8", "TEST_DS10", "Data Science Analytics Project", 2, 2),
    ("CR_SDAAN_8", "TEST_DS11", "Time Series and PCA (elective)", 2, 1),
    ("CR_SDAAN_8", "TEST_DS12", "Machine Learning (elective)", 2, 1),

    # MSc Data Science and Analytics: published codes and current page semester allocations.
    ("CR_SDAAN_9", "DATA9009", "Data Science Principles", 1, 1),
    ("CR_SDAAN_9", "STAT8010", "Introduction to R for Data Science", 1, 1),
    ("CR_SDAAN_9", "COMP8060", "Scientific Programming in Python", 1, 1),
    ("CR_SDAAN_9", "DATA9008", "Practical Data Management Systems", 1, 1),
    ("CR_SDAAN_9", "STAT9012", "Statistics and Probability", 1, 1),
    ("CR_SDAAN_9", "STAT9005", "Time Series Analysis", 1, 1),
    ("CR_SDAAN_9", "STAT9004", "Regression Analysis", 1, 2),
    ("CR_SDAAN_9", "DATA9005", "Data Analytics and Visualisation", 1, 2),
    ("CR_SDAAN_9", "COMP9060", "Applied Machine Learning", 1, 2),
    ("CR_SDAAN_9", "STAT9014", "Multivariate Modelling", 1, 2),
    ("CR_SDAAN_9", "STAT9013", "Data Mining and Statistical Modelling", 1, 2),
    ("CR_SDAAN_9", "MATH9001", "Research Methods", 1, 2),
    ("CR_SDAAN_9", "DATA9003", "Research Project - Data Science", 1, 3),
]

# The database's Module_ID is a primary key shared across programmes. De-duplicate
# the catalogue while preserving the first title encountered; programme links remain separate.
catalogue = {}
for _, code, title, _, _ in modules:
    catalogue.setdefault(code, title)

def sql_quote(value):
    return "'" + str(value).replace("'", "''") + "'"

def build_seed(dialect):
    mysql = dialect == "mysql"
    q = sql_quote
    out = ["-- MTU-oriented development seed. CRNs, calendar dates and lecturer assignments are TEST data.",
           "-- TEST_ module codes are placeholders, not official MTU module codes.",
           "-- MTU public course pages do not publish CRNs, class times, rooms or lecturer allocations.",
           ""]
    out.append("-- Academic programmes")
    out.append("INSERT INTO academic_programme (Programme_ID, Programme_Name, Num_Years, Coordinator_ID) VALUES")
    out.append(",\n".join(f"    ({q(pid)}, {q(name)}, {years}, {q(lect)})" for pid,name,years,lect in programmes) + ";")
    year_rows = []
    pyid = 1
    year_ids = {}
    for pid, _, years, _ in programmes:
        for y in range(1, years + 1):
            year_ids[(pid,y)] = pyid
            year_rows.append((pyid,pid,y))
            pyid += 1
    out.append("\nINSERT INTO programme_year (Programme_Year_ID, Programme_ID, Year_Number) VALUES")
    out.append(",\n".join(f"    ({i}, {q(pid)}, {y})" for i,pid,y in year_rows) + ";")
    out.append("\n-- Module catalogue: actual MTU codes where known; TEST_ placeholders otherwise.")
    out.append("INSERT INTO module_catalogue (Module_ID, Module_Name) VALUES")
    out.append(",\n".join(f"    ({q(code)}, {q(title)})" for code,title in catalogue.items()) + ";")
    pm_ids = {}
    out.append("\nINSERT INTO programme_module (Programme_Module_ID, Programme_ID, Module_ID) VALUES")
    pm_rows = []
    for i,(pid,code,_,_,_) in enumerate(modules,1):
        pm_ids[(pid,code)] = i
        pm_rows.append(f"    ({i}, {q(pid)}, {q(code)})")
    out.append(",\n".join(pm_rows) + ";")
    out.append("\n-- Synthetic academic calendars for development/testing, not MTU's published term dates.")
    out.append("""INSERT INTO academic_year (Academic_Year_ID, Year_Name, Start_Date, End_Date) VALUES
    (1, '2026/27', '2026-09-01', '2027-08-31'),
    (2, '2027/28', '2027-09-01', '2028-08-31');""")
    out.append("""INSERT INTO academic_semester (Semester_ID, Academic_Year_ID, Semester_Number, Start_Date, End_Date) VALUES
    (1, 1, 1, '2026-09-01', '2026-12-20'),
    (2, 1, 2, '2027-01-10', '2027-05-20'),
    (3, 1, 3, '2027-05-24', '2027-08-31'),
    (4, 2, 1, '2027-09-01', '2027-12-20'),
    (5, 2, 2, '2028-01-10', '2028-05-20'),
    (6, 2, 3, '2028-05-24', '2028-08-31');""")
    out.append("\n-- Synthetic CRNs (900001+) and lecturer assignments are test records, not MTU allocations.")
    offer_rows = []
    offer_id = 1
    for pid,code,title,year,sem in modules:
        semester_id = sem if year == 1 else sem + 3
        lecturer = dict((p,l) for p,_,_,l in programmes)[pid]
        offer_rows.append(f"    ({offer_id}, {pm_ids[(pid,code)]}, {year_ids[(pid,year)]}, {semester_id}, {900000+offer_id}, {q(lecturer)})")
        offer_id += 1
    out.append("INSERT INTO module_offering (Offering_ID, Programme_Module_ID, Programme_Year_ID, Semester_ID, CRN, Lecturer_ID) VALUES")
    out.append(",\n".join(offer_rows) + ";")
    out.append("\n-- Two sample student enrolments/registrations for workflow testing.")
    out.append(f"""INSERT INTO programme_enrollment (Enrollment_ID, Student_ID, Programme_ID, Programme_Year_ID, Start_Date, Enrollment_Status) VALUES
    (1, 'R0004444', 'CR_SDAAT_9', {year_ids[("CR_SDAAT_9",1)]}, '2026-09-01', 'ACTIVE'),
    (2, 'R0020934', 'CR_KCCMP_8', 1, '2026-09-01', 'ACTIVE');""")
    # Pick first offered module for each of the two test enrolments.
    first_pg = next(i for i,(pid,code,_,_,_) in enumerate(modules,1) if pid == "CR_SDAAT_9")
    first_cc = next(i for i,(pid,code,_,_,_) in enumerate(modules,1) if pid == "CR_KCCMP_8")
    out.append(f"""INSERT INTO module_registration (Registration_ID, Enrollment_ID, Offering_ID, Registered_At, Registration_Status) VALUES
    (1, 1, {first_pg}, '2026-09-01 09:00:00', 'ACTIVE'),
    (2, 2, {first_cc}, '2026-09-01 09:00:00', 'ACTIVE');""")
    out.append("""
-- No sample postponement applications, history, programme applications or financial transactions are seeded.
-- Account-to-person links; the ADMIN account has no student/lecturer identity.
INSERT INTO user_account_identity (USER_ID, Student_ID, Lect_ID) VALUES
    (100, NULL, 'L001'),
    (101, 'R0004444', NULL),
    (102, 'R0020934', NULL),
    (103, NULL, 'L002'),
    (104, NULL, 'L003');""")
    if not mysql:
        out.append("""
-- Identity columns were given explicit values above: move sequences past them.
SELECT setval(pg_get_serial_sequence('programme_year', 'programme_year_id'), (SELECT MAX(Programme_Year_ID) FROM programme_year));
SELECT setval(pg_get_serial_sequence('programme_module', 'programme_module_id'), (SELECT MAX(Programme_Module_ID) FROM programme_module));
SELECT setval(pg_get_serial_sequence('academic_year', 'academic_year_id'), 2);
SELECT setval(pg_get_serial_sequence('academic_semester', 'semester_id'), 6);
SELECT setval(pg_get_serial_sequence('module_offering', 'offering_id'), (SELECT MAX(Offering_ID) FROM module_offering));
SELECT setval(pg_get_serial_sequence('programme_enrollment', 'enrollment_id'), 2);
SELECT setval(pg_get_serial_sequence('module_registration', 'registration_id'), 2);""")
    return "\n".join(out) + "\n"

def replace_mysql(text):
    # Remove the old pending sample application seed, but leave the table definition intact.
    text, n = re.subn(
        r"-- One pending sample application.*?;\s*\n",
        "",
        text,
        count=1,
        flags=re.S,
    )
    if n != 1:
        raise RuntimeError("Could not locate the old MySQL sample postponement insert.")
    marker = "-- Development academic data (same as src/main/resources/databaseEntries.xml)"
    if marker not in text:
        raise RuntimeError("Could not locate the MySQL academic seed block.")
    text = text.split(marker,1)[0] + build_seed("mysql")
    text += """
-- A recorded postponement CRN must be a real module offering.
ALTER TABLE `postponements`
  ADD CONSTRAINT `fk_postponements_offering` FOREIGN KEY (`CRN`) REFERENCES `module_offering` (`CRN`)
  ON DELETE RESTRICT ON UPDATE CASCADE;
"""
    return text

def replace_postgres(text):
    text, n = re.subn(
        r"INSERT INTO postponements \(Pos_ID, Student_ID, Lect_ID, Programme_ID, Module_ID, CRN,.*?;\s*\n",
        "",
        text,
        count=1,
        flags=re.S,
    )
    if n != 1:
        raise RuntimeError("Could not locate the old PostgreSQL sample postponement insert.")
    marker = "-- Development academic data (same as src/main/resources/databaseEntries.xml)."
    if marker not in text:
        raise RuntimeError("Could not locate the PostgreSQL academic seed block.")
    prefix = text.split(marker,1)[0]
    suffix = """
-- A recorded postponement CRN must be a real module offering.
ALTER TABLE postponements ADD CONSTRAINT fk_postponements_offering
    FOREIGN KEY (CRN) REFERENCES module_offering (CRN) ON DELETE RESTRICT ON UPDATE CASCADE;

COMMIT;
"""
    return prefix + build_seed("postgres") + suffix

def replace_xml(text):
    # Rebuild a DBUnit dataset with the same preserved account/person rows and new academic records.
    root = ET.Element("dataset")
    for row in [
        ("lecturer", {"Lect_ID":"L001","Firstname":"Mary","Surname":"Griffin","Lecturer_Email":"MaryGriff@myCIT.ie"}),
        ("lecturer", {"Lect_ID":"L002","Firstname":"John","Surname":"Murphy","Lecturer_Email":"JohnM@myCIT.ie"}),
        ("lecturer", {"Lect_ID":"L003","Firstname":"David","Surname":"Johnson","Lecturer_Email":"DaveJohnson2@myCIT.ie"}),
        ("student", {"Student_ID":"R0004444","Firstname":"Bill","Surname":"O'donoghue","Student_Email":"billodonoghue17@myCIT.ie"}),
        ("student", {"Student_ID":"R0020934","Firstname":"Jean","Surname":"Maguire","Student_Email":"jeanmaguire6@myCIT.ie"}),
    ]:
        ET.SubElement(root,row[0],row[1])
    for pid,name,years,lect in programmes:
        ET.SubElement(root,"academic_programme",{"Programme_ID":pid,"Programme_Name":name,"Num_Years":str(years),"Coordinator_ID":lect})
    pyid = 1
    year_ids = {}
    for pid,_,years,_ in programmes:
        for y in range(1,years+1):
            year_ids[(pid,y)] = pyid
            ET.SubElement(root,"programme_year",{"Programme_Year_ID":str(pyid),"Programme_ID":pid,"Year_Number":str(y)})
            pyid += 1
    for code,title in catalogue.items():
        ET.SubElement(root,"module_catalogue",{"Module_ID":code,"Module_Name":title})
    pm_ids={}
    for i,(pid,code,_,_,_) in enumerate(modules,1):
        pm_ids[(pid,code)] = i
        ET.SubElement(root,"programme_module",{"Programme_Module_ID":str(i),"Programme_ID":pid,"Module_ID":code})
    ET.SubElement(root,"academic_year",{"Academic_Year_ID":"1","Year_Name":"2026/27","Start_Date":"2026-09-01","End_Date":"2027-08-31"})
    ET.SubElement(root,"academic_year",{"Academic_Year_ID":"2","Year_Name":"2027/28","Start_Date":"2027-09-01","End_Date":"2028-08-31"})
    dates=[("2026-09-01","2026-12-20"),("2027-01-10","2027-05-20"),("2027-05-24","2027-08-31"),
           ("2027-09-01","2027-12-20"),("2028-01-10","2028-05-20"),("2028-05-24","2028-08-31")]
    for sid,(start,end) in enumerate(dates,1):
        ET.SubElement(root,"academic_semester",{"Semester_ID":str(sid),"Academic_Year_ID":"1" if sid<=3 else "2","Semester_Number":str((sid-1)%3+1),"Start_Date":start,"End_Date":end})
    for i,(pid,code,title,year,sem) in enumerate(modules,1):
        ET.SubElement(root,"module_offering",{"Offering_ID":str(i),"Programme_Module_ID":str(pm_ids[(pid,code)]),"Programme_Year_ID":str(year_ids[(pid,year)]),"Semester_ID":str(sem if year==1 else sem+3),"CRN":str(900000+i),"Lecturer_ID":dict((p,l) for p,_,_,l in programmes)[pid]})
    ET.SubElement(root,"programme_enrollment",{"Enrollment_ID":"1","Student_ID":"R0004444","Programme_ID":"CR_SDAAT_9","Programme_Year_ID":str(year_ids[("CR_SDAAT_9",1)]),"Start_Date":"2026-09-01","Enrollment_Status":"ACTIVE"})
    ET.SubElement(root,"programme_enrollment",{"Enrollment_ID":"2","Student_ID":"R0020934","Programme_ID":"CR_KCCMP_8","Programme_Year_ID":str(year_ids[("CR_KCCMP_8",1)]),"Start_Date":"2026-09-01","Enrollment_Status":"ACTIVE"})
    pg_offering=next(i for i,(p,_,_,_,_) in enumerate(modules,1) if p=="CR_SDAAT_9")
    cc_offering=next(i for i,(p,_,_,_,_) in enumerate(modules,1) if p=="CR_KCCMP_8")
    ET.SubElement(root,"module_registration",{"Registration_ID":"1","Enrollment_ID":"1","Offering_ID":str(pg_offering),"Registered_At":"2026-09-01 09:00:00","Registration_Status":"ACTIVE"})
    ET.SubElement(root,"module_registration",{"Registration_ID":"2","Enrollment_ID":"2","Offering_ID":str(cc_offering),"Registered_At":"2026-09-01 09:00:00","Registration_Status":"ACTIVE"})
    # Preserve the SQL scripts' existing account IDs, usernames and role assignments.
    for uid,username in [(100,"L001"),(101,"R0004444"),(102,"R0020934"),(103,"L002"),(104,"L003"),(105,"ADMIN")]:
        ET.SubElement(root,"users",{"USER_ID":str(uid),"USERNAME":username,"PASSWORD":"123456","ENABLED":"TRUE"})
    for rid,uid,role in [(0,100,"ROLE_LECTURER"),(1,101,"ROLE_USER"),(2,102,"ROLE_USER"),(3,103,"ROLE_LECTURER"),(4,104,"ROLE_LECTURER"),(5,105,"ROLE_ADMIN")]:
        ET.SubElement(root,"user_roles",{"USER_ROLE_ID":str(rid),"USER_ID":str(uid),"AUTHORITY":role})
    for uid,sid,lid in [(100,None,"L001"),(101,"R0004444",None),(102,"R0020934",None),(103,None,"L002"),(104,None,"L003")]:
        attrs={"USER_ID":str(uid)}
        if sid: attrs["Student_ID"]=sid
        if lid: attrs["Lect_ID"]=lid
        ET.SubElement(root,"user_account_identity",attrs)
    ET.indent(root, space="    ")
    return '<?xml version="1.0" encoding="UTF-8"?>\n' + ET.tostring(root,encoding="unicode") + "\n"

def main():
    for path in (MYSQL,POSTGRES,XML):
        if not path.exists():
            raise FileNotFoundError(f"Expected project file not found: {path}")
    original = {p:p.read_text(encoding="utf-8") for p in (MYSQL,POSTGRES,XML)}
    updated = {
        MYSQL: replace_mysql(original[MYSQL]),
        POSTGRES: replace_postgres(original[POSTGRES]),
        XML: replace_xml(original[XML]),
    }
    # Basic guardrails before writing anything.
    for p,content in updated.items():
        if "KCMSD" in content or "KCLDC" in content or "COMP8040" in content:
            raise RuntimeError(f"Old demo academic seed still appears in {p.name}")
    for p,content in updated.items():
        p.with_suffix(p.suffix + ".bak").write_text(original[p],encoding="utf-8")
    for p,content in updated.items():
        p.write_text(content,encoding="utf-8")
    print("Updated locally:")
    for p in updated:
        print(f"  {p.relative_to(ROOT)}")
        print(f"  Backup: {p.name}.bak")
    print(f"Programmes: {len(programmes)}")
    print(f"Programme-module rows: {len(modules)}")
    print(f"Unique module catalogue entries: {len(catalogue)}")
    print(f"Test offerings / CRNs: {len(modules)} / 900001-{900000+len(modules)}")
    print("No application, postponement history, programme application, payment, refund or webhook sample rows were added.")
    print("IMPORTANT: inspect TEST_ module codes and synthetic CRNs before using this as anything other than development seed data.")

if __name__ == "__main__":
    main()
