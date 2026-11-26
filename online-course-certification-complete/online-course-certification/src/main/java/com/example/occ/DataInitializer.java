package com.example.occ;

import org.springframework.boot.CommandLineRunner;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;

@Component
public class DataInitializer implements CommandLineRunner {
    private final JdbcTemplate db;
    private final BCryptPasswordEncoder encoder = new BCryptPasswordEncoder();
    public DataInitializer(JdbcTemplate db) { this.db = db; }

    @Override public void run(String... args) {
        Integer count = db.queryForObject("SELECT COUNT(*) FROM courses", Integer.class);
        if (count != null && count > 0) { ensureAdmin(); return; }
        String[][] courses = {
            {"Java Programming","Programming","Beginner to Intermediate","6 weeks","Learn Java syntax, object-oriented programming and core APIs.","Write Java programs; apply OOP; use collections and exceptions."},
            {"Spring Boot Development","Backend Development","Intermediate","6 weeks","Build production-style REST services with Spring Boot.","Create REST APIs; use JDBC and databases; structure backend applications."},
            {"Full Stack Web Development","Web Development","Beginner","8 weeks","Learn browser technologies and connect a web UI to backend services.","Build responsive pages; use JavaScript; consume REST APIs."},
            {"React JS","Frontend Development","Intermediate","5 weeks","Build component-based user interfaces with React.","Create components; manage state; fetch data from APIs."},
            {"Python Programming","Programming","Beginner","5 weeks","Learn Python fundamentals, functions, data structures and files.","Write Python scripts; use collections; build small applications."},
            {"MySQL Database Management","Database","Beginner to Intermediate","4 weeks","Design relational databases and write effective SQL queries.","Design tables; query related data; use joins and transactions."},
            {"C Programming","Programming","Beginner","5 weeks","Understand procedural programming, pointers and memory concepts.","Write structured C programs; use arrays and pointers; process files."},
            {"Data Structures and Algorithms","Computer Science","Intermediate","7 weeks","Study common data structures and algorithmic problem solving.","Choose data structures; implement searches and sorts; analyze complexity."},
            {"Cloud Computing with AWS","Cloud Computing","Beginner to Intermediate","5 weeks","Understand cloud concepts and core AWS services.","Explain cloud models; understand EC2 and S3; apply basic IAM concepts."},
            {"Machine Learning Fundamentals","Artificial Intelligence","Intermediate","7 weeks","Explore data preparation, supervised learning and model evaluation.","Prepare datasets; understand regression and classification; evaluate models."}
        };
        String[][] topicNames = {
            {"Introduction and setup","Variables and data types","Operators and control flow","Object-oriented programming","Arrays and collections","Exceptions and file handling"},
            {"Spring and dependency injection","Spring Boot project structure","REST controllers and HTTP","Validation and error handling","Database access with JDBC","Testing and application configuration"},
            {"How the web works","HTML page structure","CSS styling and layout","JavaScript fundamentals","DOM and browser events","Calling REST APIs"},
            {"React introduction and setup","JSX and components","Props and component composition","State and event handling","Hooks and effects","Routing and API integration"},
            {"Python setup and syntax","Variables and built-in types","Conditions and loops","Functions and modules","Lists dictionaries and sets","Files and exception handling"},
            {"Relational database concepts","Creating databases and tables","SELECT filtering and sorting","Joins and relationships","Grouping and subqueries","Indexes and transactions"},
            {"C language and compilation","Variables and operators","Conditions and loops","Functions and arrays","Pointers and structures","Strings and file handling"},
            {"Algorithm analysis and Big O","Arrays and linked lists","Stacks and queues","Hash tables and maps","Trees and graphs","Searching and sorting"},
            {"Cloud computing fundamentals","AWS global infrastructure","Identity and access management","Compute with EC2","Storage with S3","Databases and deployment basics"},
            {"Machine learning overview","Python and data preparation","Training and test datasets","Linear regression","Classification basics","Model evaluation and overfitting"}
        };
        for (int c=0;c<courses.length;c++) {
            db.update("INSERT INTO courses(title,category,level,duration,description,objectives,active) VALUES(?,?,?,?,?,?,TRUE)", courses[c][0],courses[c][1],courses[c][2],courses[c][3],courses[c][4],courses[c][5]);
            Long courseId = db.queryForObject("SELECT MAX(id) FROM courses", Long.class);
            for (int t=0;t<topicNames[c].length;t++) {
                String title=topicNames[c][t];
                String summary="Learn the key concepts of "+title.toLowerCase()+" with examples and practical guidance.";
                String content="<h3>"+title+"</h3><p>This lesson introduces <strong>"+title.toLowerCase()+"</strong> as part of "+courses[c][0]+".</p><h4>What you will learn</h4><ul><li>Understand the core concepts and terminology.</li><li>Recognize where and why the concept is used.</li><li>Apply the idea through a small practical example.</li></ul><h4>Study notes</h4><p>Read the explanation carefully, write down important terms, and practise the concept in your development environment. Try to explain the topic in your own words before taking the assessment.</p><p><strong>Tip:</strong> Review the previous topic when a concept depends on earlier knowledge.</p>";
                db.update("INSERT INTO topics(course_id,topic_order,title,summary,content) VALUES(?,?,?,?,?)",courseId,t+1,title,summary,content);
                Long topicId=db.queryForObject("SELECT MAX(id) FROM topics",Long.class);
                String[][] qs = {
                    {"Which action is the best first step when learning this topic?","Understand its purpose and core concepts","Skip directly to advanced features","Memorize unrelated terms","Avoid practical examples","0","Start by understanding the purpose and fundamentals."},
                    {"How should you strengthen your understanding?","Practise with a small relevant example","Only read the title","Ignore errors and feedback","Avoid reviewing notes","0","Practical exercises help turn concepts into usable skills."},
                    {"What is a good way to check your learning?","Explain the concept and apply it to a task","Copy answers without understanding","Skip the assessment","Study only the last page","0","Explaining and applying a concept is a useful learning check."}
                };
                for(String[] q:qs) db.update("INSERT INTO questions(topic_id,question_text,option_a,option_b,option_c,option_d,correct_option,explanation) VALUES(?,?,?,?,?,?,?,?)",topicId,q[0],q[1],q[2],q[3],q[4],Integer.parseInt(q[5]),q[6]);
            }
        }
        ensureAdmin();
    }
    private void ensureAdmin() {
        Integer n=db.queryForObject("SELECT COUNT(*) FROM users WHERE email=?",Integer.class,"admin@example.com");
        if(n==null || n==0) db.update("INSERT INTO users(name,email,password_hash,role) VALUES(?,?,?,?)","Demo Administrator","admin@example.com",encoder.encode("Admin@123"),"ADMIN");
    }
}
