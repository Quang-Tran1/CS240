    package mars.mips.instructions.customlangs;
    import mars.simulator.*;
    import mars.mips.hardware.*;
    import mars.*;
    import mars.util.*;
    import mars.assembler.*;
    import mars.mips.instructions.*;
    import java.util.*;

/**
 * Caveman Assembly: MIPS for cavemen.
 *
 * Spec (CS240 final project):
 *   - All CAPS for keywords
 *   - Registers $t -> rock   ($t0 = rock0 ... $t9 = rock9)
 *   - Memory is the cave     (lw $t0, 0($t1)  ->  GRAB rock0 FROM cave(rock1 + 0))
 *
 * HOW IT FITS INTO MARS
 * MARS only knows registers that start with '$' and wants every line to start with the
 * instruction name. Caveman lines like "rock0 BE rock1 AND 15" break both rules. To make
 * them work from this one file, every caveman word (rock0..rock9, BE, AND, FROM, cave, ...)
 * is registered as an instruction name. That way the MARS tokenizer sees each word as a
 * known token, any line can start with a rock, and the words pass straight through the
 * assembler. Each instruction's simulate() then reads the words of its own source line,
 * checks the caveman grammar, and does the work.
 *
 * Because rocks are words (not $ registers), MARS does not pack register numbers into the
 * machine code; only numbers and labels are encoded. Grammar mistakes in the filler words
 * (e.g. "IF rock1 SOME rock2 ...") are reported when the line runs.
 */
public class CavemanAssembly extends CustomAssembly{

    // ------------------------------------------------------------------ names ----------
    @Override
    public String getName(){
        return "Caveman Assembly";
    }

    @Override
    public String getDescription(){
        return "UGH. MIPS for cavemen. Rocks hold numbers, the cave holds rocks.";
    }

    // --------------------------------------------------------------- the rocks ---------
    /** rock0-rock7 are $t0-$t7 (registers 8-15); rock8, rock9 are $t8, $t9 (24, 25). */
    private static final int[] ROCK_REGISTERS = {8, 9, 10, 11, 12, 13, 14, 15, 24, 25};
    private static final int ZERO_REGISTER = 0;     // NOTHING
    private static final int RETURN_REGISTER = 31;  // HOME ($ra), filled in by HUNT
    private static final int HI_REGISTER = 33;
    private static final int LO_REGISTER = 34;

    /** Every rock word the caveman knows, mapped to its MIPS register number. */
    private static final Map<String, Integer> ROCKS = new HashMap<String, Integer>();
    static {
        for (int i = 0; i < ROCK_REGISTERS.length; i++)
            ROCKS.put("rock" + i, ROCK_REGISTERS[i]);
        ROCKS.put("NOTHING", ZERO_REGISTER);
        ROCKS.put("HOME", RETURN_REGISTER);
    }

    // ---------------------------------------------------------- line helpers -----------
    /** The words of the statement, without its label and comment. */
    private static String[] words(ProgramStatement statement){
        TokenList tokens = statement.getStrippedTokenList();
        String[] result = new String[tokens.size()];
        for (int i = 0; i < tokens.size(); i++)
            result[i] = tokens.get(i).getValue();
        return result;
    }

    /** Register number for a rock word, or a caveman complaint. */
    private static int rock(ProgramStatement statement, String word) throws ProcessingException{
        Integer reg = ROCKS.get(word);
        if (reg == null)
            throw new ProcessingException(statement,
                "UGH! \"" + word + "\" not a rock. Use rock0-rock9, NOTHING or HOME.");
        return reg;
    }

    /** Value held by a rock word. */
    private static int value(ProgramStatement statement, String word) throws ProcessingException{
        return RegisterFile.getValue(rock(statement, word));
    }

    /** Checks that a keyword is written exactly (CAPS) where the grammar wants it. */
    private static void expect(ProgramStatement statement, String found, String wanted) throws ProcessingException{
        if (!found.equals(wanted))
            throw new ProcessingException(statement,
                "UGH! Caveman want \"" + wanted + "\" but see \"" + found + "\".");
    }

    private static void expectLength(ProgramStatement statement, String[] w, int length) throws ProcessingException{
        if (w.length != length)
            throw new ProcessingException(statement, "UGH! Caveman not understand this line.");
    }

    /** Same overflow rule as MIPS add/addi/sub. */
    private static int checkedAdd(ProgramStatement statement, int a, int b) throws ProcessingException{
        int sum = a + b;
        if ((a >= 0 && b >= 0 && sum < 0) || (a < 0 && b < 0 && sum >= 0))
            throw new ProcessingException(statement, "UGH! Too many rocks (arithmetic overflow)",
                Exceptions.ARITHMETIC_OVERFLOW_EXCEPTION);
        return sum;
    }

    private static int checkedSub(ProgramStatement statement, int a, int b) throws ProcessingException{
        int diff = a - b;
        if ((a >= 0 && b < 0 && diff < 0) || (a < 0 && b >= 0 && diff >= 0))
            throw new ProcessingException(statement, "UGH! Too many rocks (arithmetic overflow)",
                Exceptions.ARITHMETIC_OVERFLOW_EXCEPTION);
        return diff;
    }

    /** Prints the null-terminated string at address (like syscall 4). */
    private static void yellString(ProgramStatement statement, int address) throws ProcessingException{
        try{
            char ch = (char) Globals.memory.getByte(address);
            while (ch != 0){
                SystemIO.printString(String.valueOf(ch));
                address++;
                ch = (char) Globals.memory.getByte(address);
            }
        } catch (AddressErrorException e){
            throw new ProcessingException(statement, e);
        }
    }

    /** Pads a binary number to the given width. */
    private static String bits(int value, int width){
        String s = Integer.toBinaryString(value);
        while (s.length() < width)
            s = "0" + s;
        return s;
    }

    // ------------------------------------------------- shared simulation code ----------
    /**
     * Every line that starts with a rock lands here:
     *   rockN BE rockA AND 15             (addi)
     *   rockN BE rockA AND rockB          (add)
     *   rockN BE rockA TAKE AWAY rockB    (sub)
     *   rockN BE rockA SMALLER rockB?     (slt)   also: SMALLER rockB ?
     *   rockN BE rockA LEFTOVER 15        (rem)   also: LEFTOVER rockB
     */
    private static final SimulationCode ROCK_LINE = new SimulationCode(){
        public void simulate(ProgramStatement statement) throws ProcessingException{
            String[] w = words(statement);
            int dest = rock(statement, w[0]);
            if (w.length < 2)
                throw new ProcessingException(statement, "UGH! Caveman not understand this line.");
            expect(statement, w[1], "BE");
            int a = value(statement, w[2]);
            int result;

            if (w.length == 5 && w[3].equals("AND")){
                if (TokenTypes.isIntegerTokenType(statement.getStrippedTokenList().get(4).getType())){
                    int imm = statement.getOperands()[0] << 16 >> 16;   // addi
                    result = checkedAdd(statement, a, imm);
                } else{
                    result = checkedAdd(statement, a, value(statement, w[4]));   // add
                }
            } else if (w.length == 5 && w[3].equals("LEFTOVER")){
                int divisor;                                               // rem
                if (TokenTypes.isIntegerTokenType(statement.getStrippedTokenList().get(4).getType()))
                    divisor = statement.getOperands()[0] << 16 >> 16;
                else
                    divisor = value(statement, w[4]);
                if (divisor == 0)
                    throw new ProcessingException(statement,
                        "UGH! Caveman cannot share rocks between NOTHING (divide by zero).",
                        Exceptions.ARITHMETIC_OVERFLOW_EXCEPTION);
                result = a % divisor;   // sign follows a, same as MIPS rem
            } else if (w.length == 5 && w[3].equals("SMALLER") && w[4].endsWith("?")){
                String b = w[4].substring(0, w[4].length() - 1);           // slt, "rock2?"
                result = (a < value(statement, b)) ? 1 : 0;
            } else if (w.length == 6 && w[3].equals("SMALLER") && w[5].equals("?")){
                result = (a < value(statement, w[4])) ? 1 : 0;             // slt, "rock2 ?"
            } else if (w.length == 6 && w[3].equals("TAKE")){
                expect(statement, w[4], "AWAY");
                result = checkedSub(statement, a, value(statement, w[5])); // sub
            } else{
                throw new ProcessingException(statement,
                    "UGH! After BE, caveman want AND, TAKE AWAY, SMALLER or LEFTOVER.");
            }
            RegisterFile.updateRegister(dest, result);
        }
    };

    /** Filler words are only parts of other lines; running one alone is an error. */
    private static final SimulationCode FILLER = new SimulationCode(){
        public void simulate(ProgramStatement statement) throws ProcessingException{
            throw new ProcessingException(statement,
                "UGH! \"" + words(statement)[0] + "\" is caveman word, not caveman action.");
        }
    };

    // ------------------------------------------------------------ instructions ---------
    private void add(String example, String description, BasicInstructionFormat format,
                     String mask, SimulationCode code){
        instructionList.add(new BasicInstruction(example, description, format, mask, code));
    }

    @Override
    protected void populate(){

        // ===== The spec table =========================================================

        // lw $t0, 0($t1)
        add("GRAB rock0 FROM cave(rock1 + -100)",
            "GRAB : rock0 = word in the cave at (rock1 + offset).  MIPS lw.  Keep spaces around +",
            BasicInstructionFormat.I_FORMAT,
            "100011 00000 00000 ffffffffffffffff",
            new SimulationCode(){
                public void simulate(ProgramStatement statement) throws ProcessingException{
                    String[] w = words(statement);
                    expectLength(statement, w, 9);
                    expect(statement, w[0], "GRAB");
                    expect(statement, w[2], "FROM");
                    expect(statement, w[3], "cave");
                    int dest = rock(statement, w[1]);
                    int address = value(statement, w[5]) + statement.getOperands()[0];
                    try{
                        RegisterFile.updateRegister(dest, Globals.memory.getWord(address));
                    } catch (AddressErrorException e){
                        throw new ProcessingException(statement, e);
                    }
                }
            });

        // sw $t0, 0($t1)
        add("STASH rock0 IN cave(rock1 + -100)",
            "STASH : put rock0 in the cave at (rock1 + offset).  MIPS sw.  Keep spaces around +",
            BasicInstructionFormat.I_FORMAT,
            "101011 00000 00000 ffffffffffffffff",
            new SimulationCode(){
                public void simulate(ProgramStatement statement) throws ProcessingException{
                    String[] w = words(statement);
                    expectLength(statement, w, 9);
                    expect(statement, w[0], "STASH");
                    expect(statement, w[2], "IN");
                    expect(statement, w[3], "cave");
                    int address = value(statement, w[5]) + statement.getOperands()[0];
                    try{
                        Globals.memory.setWord(address, value(statement, w[1]));
                    } catch (AddressErrorException e){
                        throw new ProcessingException(statement, e);
                    }
                }
            });

        // addi / add / sub / slt: lines that start with a rock. MARS needs one instruction
        // per starting rock and per line shape, so rock0 lists every form and rock1-rock9
        // list the three shapes. All of them share ROCK_LINE.
        for (int n = 0; n < ROCK_REGISTERS.length; n++){
            String r = "rock" + n;
            String a = "rock" + ((n + 1) % 10);
            String b = "rock" + ((n + 2) % 10);
            String dest = bits(ROCK_REGISTERS[n], 5);
            String who = (n == 0) ? "" : "  (" + r + " goes first; same as the rock0 lines)";

            add(r + " BE " + a + " AND -100",
                "BE AND number : " + r + " = " + a + " + number (-32768..32767).  MIPS addi" + who,
                BasicInstructionFormat.I_FORMAT,
                "001000 00000 " + dest + " ffffffffffffffff", ROCK_LINE);
            add(r + " BE " + a + " AND " + b,
                "BE AND : " + r + " = " + a + " + " + b + ".  MIPS add" + who,
                BasicInstructionFormat.R_FORMAT,
                "000000 00000 00000 " + dest + " 00000 100000", ROCK_LINE);
            if (n == 0){
                add(r + " BE " + a + " SMALLER " + b + "?",
                    "BE SMALLER? : " + r + " = 1 if " + a + " < " + b + ", else 0.  MIPS slt",
                    BasicInstructionFormat.R_FORMAT,
                    "000000 00000 00000 " + dest + " 00000 101010", ROCK_LINE);
            }
            add(r + " BE " + a + " TAKE AWAY " + b,
                "BE TAKE AWAY : " + r + " = " + a + " - " + b + ".  MIPS sub" + who,
                BasicInstructionFormat.R_FORMAT,
                "000000 00000 00000 " + dest + " 00000 100010", ROCK_LINE);
            if (n == 0){
                add(r + " BE " + a + " SMALLER " + b + " ?",
                    "BE SMALLER ? : same as SMALLER " + b + "? with a space before the ?.  MIPS slt",
                    BasicInstructionFormat.R_FORMAT,
                    "000000 00000 00000 " + dest + " 00001 101010", ROCK_LINE);
                // Remainder. Same line shapes as AND, so every rock can already use it;
                // these two entries are here so it shows up in Help.
                add(r + " BE " + a + " LEFTOVER 15",
                    "BE LEFTOVER number : " + r + " = what is left after splitting " + a
                        + " into piles of number.  MIPS rem",
                    BasicInstructionFormat.I_FORMAT,
                    "011110 00000 " + dest + " ffffffffffffffff", ROCK_LINE);
                add(r + " BE " + a + " LEFTOVER " + b,
                    "BE LEFTOVER : " + r + " = " + a + " % " + b + ".  MIPS rem",
                    BasicInstructionFormat.R_FORMAT,
                    "000000 00000 00000 " + dest + " 00010 011010", ROCK_LINE);
            }
        }

        // mult $t1, $t2
        add("SMASH rock1 rock2",
            "SMASH : multiply rock1 by rock2.  Low half goes to LO, high half to HI.  MIPS mult (use EAT to get it)",
            BasicInstructionFormat.R_FORMAT,
            "000000 00000 00000 00000 00000 011000",
            new SimulationCode(){
                public void simulate(ProgramStatement statement) throws ProcessingException{
                    String[] w = words(statement);
                    expectLength(statement, w, 3);
                    expect(statement, w[0], "SMASH");
                    long product = (long) value(statement, w[1]) * (long) value(statement, w[2]);
                    RegisterFile.updateRegister(HI_REGISTER, (int) (product >> 32));
                    RegisterFile.updateRegister(LO_REGISTER, (int) product);
                }
            });

        // beq $t1, $t2, label   and   bne $t1, $t2, label
        add("IF rock1 SAME rock2 RUN TO label",
            "IF SAME : if rock1 == rock2, run to label.  MIPS beq",
            BasicInstructionFormat.I_BRANCH_FORMAT,
            "000100 00000 00000 ffffffffffffffff",
            new SimulationCode(){
                public void simulate(ProgramStatement statement) throws ProcessingException{
                    String[] w = words(statement);
                    expectLength(statement, w, 7);
                    expect(statement, w[0], "IF");
                    expect(statement, w[2], "SAME");
                    expect(statement, w[4], "RUN");
                    expect(statement, w[5], "TO");
                    if (value(statement, w[1]) == value(statement, w[3]))
                        Globals.instructionSet.processBranch(statement.getOperands()[0]);
                }
            });
        add("IF rock1 NOT SAME rock2 RUN TO label",
            "IF NOT SAME : if rock1 != rock2, run to label.  MIPS bne",
            BasicInstructionFormat.I_BRANCH_FORMAT,
            "000101 00000 00000 ffffffffffffffff",
            new SimulationCode(){
                public void simulate(ProgramStatement statement) throws ProcessingException{
                    String[] w = words(statement);
                    expectLength(statement, w, 8);
                    expect(statement, w[0], "IF");
                    expect(statement, w[2], "NOT");
                    expect(statement, w[3], "SAME");
                    expect(statement, w[5], "RUN");
                    expect(statement, w[6], "TO");
                    if (value(statement, w[1]) != value(statement, w[4]))
                        Globals.instructionSet.processBranch(statement.getOperands()[0]);
                }
            });

        // j label
        add("RUN TO label",
            "RUN TO : jump to label.  MIPS j",
            BasicInstructionFormat.J_FORMAT,
            "000010 ffffffffffffffffffffffffff",
            new SimulationCode(){
                public void simulate(ProgramStatement statement) throws ProcessingException{
                    String[] w = words(statement);
                    expect(statement, w[0], "RUN");
                    expect(statement, w[1], "TO");
                    Globals.instructionSet.processJump(
                        (RegisterFile.getProgramCounter() & 0xF0000000) | (statement.getOperands()[0] << 2));
                }
            });

        // jal label
        add("HUNT label",
            "HUNT : go hunt at label, remember the way HOME.  MIPS jal (HOME is $ra)",
            BasicInstructionFormat.J_FORMAT,
            "000011 ffffffffffffffffffffffffff",
            new SimulationCode(){
                public void simulate(ProgramStatement statement) throws ProcessingException{
                    expect(statement, words(statement)[0], "HUNT");
                    Globals.instructionSet.processReturnAddress(RETURN_REGISTER);
                    Globals.instructionSet.processJump(
                        (RegisterFile.getProgramCounter() & 0xF0000000) | (statement.getOperands()[0] << 2));
                }
            });

        // jr $t1
        add("RUN WHERE rock1 SAY",
            "RUN WHERE SAY : jump to the address in rock1.  MIPS jr.  RUN WHERE HOME SAY returns from HUNT",
            BasicInstructionFormat.R_FORMAT,
            "000000 00000 00000 00000 00000 001000",
            new SimulationCode(){
                public void simulate(ProgramStatement statement) throws ProcessingException{
                    String[] w = words(statement);
                    expectLength(statement, w, 4);
                    expect(statement, w[0], "RUN");
                    expect(statement, w[1], "WHERE");
                    expect(statement, w[3], "SAY");
                    Globals.instructionSet.processJump(value(statement, w[2]));
                }
            });

        // ===== Extras: not in the spec table, but programs need them =================

        // mflo: without it the result of SMASH is stuck in LO
        add("EAT rock0",
            "EAT : rock0 = what the last SMASH made (low 32 bits).  MIPS mflo",
            BasicInstructionFormat.R_FORMAT,
            "000000 00000 00000 00000 00000 010010",
            new SimulationCode(){
                public void simulate(ProgramStatement statement) throws ProcessingException{
                    String[] w = words(statement);
                    expectLength(statement, w, 2);
                    expect(statement, w[0], "EAT");
                    RegisterFile.updateRegister(rock(statement, w[1]), RegisterFile.getValue(LO_REGISTER));
                }
            });

        // la: memory lines need an address in a rock
        add("POINT rock0 AT label",
            "POINT AT : rock0 = address of label (find the cave spot).  MIPS la",
            BasicInstructionFormat.I_FORMAT,
            "001111 00000 00000 ffffffffffffffff",
            new SimulationCode(){
                public void simulate(ProgramStatement statement) throws ProcessingException{
                    String[] w = words(statement);
                    expectLength(statement, w, 4);
                    expect(statement, w[0], "POINT");
                    expect(statement, w[2], "AT");
                    RegisterFile.updateRegister(rock(statement, w[1]), statement.getOperands()[0]);
                }
            });

        // print integer (syscall 1)
        add("YELL rock0",
            "YELL : print the number in rock0.  syscall 1",
            BasicInstructionFormat.R_FORMAT,
            "000000 00000 00000 00000 00001 001100",
            new SimulationCode(){
                public void simulate(ProgramStatement statement) throws ProcessingException{
                    String[] w = words(statement);
                    expectLength(statement, w, 2);
                    expect(statement, w[0], "YELL");
                    if (ROCKS.containsKey(w[1])){
                        SystemIO.printString(Integer.toString(value(statement, w[1])));
                        return;
                    }
                    // A label whose name is also a caveman word (MARS matches names without
                    // caring about case, e.g. "smaller" vs SMALLER) lands here: print its string.
                    int address = statement.getSourceMIPSprogram().getLocalSymbolTable()
                                           .getAddressLocalOrGlobal(w[1]);
                    if (address == SymbolTable.NOT_FOUND)
                        throw new ProcessingException(statement,
                            "UGH! \"" + w[1] + "\" not a rock and not a label.");
                    yellString(statement, address);
                }
            });

        // print string (syscall 4)
        add("YELL label",
            "YELL : print the .asciiz string at label.  syscall 4",
            BasicInstructionFormat.I_FORMAT,
            "011101 00000 00100 ffffffffffffffff",
            new SimulationCode(){
                public void simulate(ProgramStatement statement) throws ProcessingException{
                    expect(statement, words(statement)[0], "YELL");
                    yellString(statement, statement.getOperands()[0]);
                }
            });

        // read integer (syscall 5)
        add("HEAR rock0",
            "HEAR : read a number from the keyboard into rock0.  syscall 5",
            BasicInstructionFormat.R_FORMAT,
            "000000 00000 00000 00000 00101 001100",
            new SimulationCode(){
                public void simulate(ProgramStatement statement) throws ProcessingException{
                    String[] w = words(statement);
                    expectLength(statement, w, 2);
                    expect(statement, w[0], "HEAR");
                    int dest = rock(statement, w[1]);
                    try{
                        RegisterFile.updateRegister(dest, SystemIO.readInteger(5));
                    } catch (NumberFormatException e){
                        throw new ProcessingException(statement, "UGH! That not a number.",
                            Exceptions.SYSCALL_EXCEPTION);
                    }
                }
            });

        // exit (syscall 10)
        add("SLEEP",
            "SLEEP : caveman done, end the program.  syscall 10",
            BasicInstructionFormat.R_FORMAT,
            "000000 00000 00000 00000 01010 001100",
            new SimulationCode(){
                public void simulate(ProgramStatement statement) throws ProcessingException{
                    expect(statement, words(statement)[0], "SLEEP");
                    throw new ProcessingException();   // same as MIPS exit syscall
                }
            });

        // ===== Caveman words ==========================================================
        // MARS only lets a word through the assembler if it is an instruction name, so
        // every word used inside a caveman line is listed here.
        String[][] fillers = {
            {"BE",      "rock0 BE ..."},
            {"AND",     "rock0 BE rock1 AND ..."},
            {"TAKE",    "rock0 BE rock1 TAKE AWAY rock2"},
            {"AWAY",    "rock0 BE rock1 TAKE AWAY rock2"},
            {"SMALLER", "rock0 BE rock1 SMALLER rock2?"},
            {"LEFTOVER","rock0 BE rock1 LEFTOVER 15"},
            {"?",       "rock0 BE rock1 SMALLER rock2 ?"},
            {"FROM",    "GRAB rock0 FROM cave(...)"},
            {"IN",      "STASH rock0 IN cave(...)"},
            {"cave",    "GRAB / STASH ... cave(rock1 + 0)"},
            {"SAME",    "IF rock1 SAME rock2 RUN TO label"},
            {"NOT",     "IF rock1 NOT SAME rock2 RUN TO label"},
            {"TO",      "RUN TO label"},
            {"WHERE",   "RUN WHERE rock1 SAY"},
            {"SAY",     "RUN WHERE rock1 SAY"},
            {"AT",      "POINT rock0 AT label"},
            {"NOTHING", "a rock that is always 0 ($zero), e.g. rock0 BE NOTHING AND 5"},
            {"HOME",    "a rock holding the way back from HUNT ($ra), e.g. RUN WHERE HOME SAY"},
        };
        int id = 0;
        for (String[] f : fillers){
            add(f[0], "Caveman word, used in: " + f[1] + ".  Not an action alone",
                BasicInstructionFormat.R_FORMAT,
                "111111 " + bits(id++, 10) + " 0000000000000000", FILLER);
        }
        // rock0? .. rock9? so "SMALLER rock2?" can be written without a space
        for (int n = 0; n < ROCK_REGISTERS.length; n++){
            add("rock" + n + "?", "Caveman word, used in: rock0 BE rock1 SMALLER rock" + n + "?.  Not an action alone",
                BasicInstructionFormat.R_FORMAT,
                "111111 " + bits(id++, 10) + " 0000000000000000", FILLER);
        }
    }
}
