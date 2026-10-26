import java.util.Scanner;
import java.io.File;
import java.io.FileOutputStream;
import java.io.PrintWriter;
import java.util.HashMap;
import java.util.ArrayList;
import java.util.Arrays;

public class Assembler {

    public static final int DATA_ADDRESS = 0x10010000;
    public static final int TEXT_ADDRESS = 0x00400000;

    public static void main(String[] args) {
        File file = new File("./inputs/FizzBuzz.asm");

        HashMap<String, Integer> registers = new HashMap<>();
        registers.put("$zero", 0b00000);
        registers.put("$at", 0b00001);
        registers.put("$v0", 0b00010);
        registers.put("$a0", 0b00100);
        registers.put("$t0", 0b01000);
        registers.put("$t1", 0b01001);
        registers.put("$t2", 0b01010);

        HashMap<String, Integer> labels = new HashMap<>();
        ArrayList<Instruction> instructions = new ArrayList<>();

        Integer dataAddressCounter = DATA_ADDRESS;
        Integer textAddressCounter = TEXT_ADDRESS;

        boolean isData = false;

        try (Scanner scanner = new Scanner(file);
             PrintWriter dataWriter = new PrintWriter("./outputs/fizzbuzz-data.txt")) {
            while (scanner.hasNextLine()) {
                String line = scanner.nextLine();

                if (line.trim().isEmpty()) {
                    continue;
                }

                if (line.contains(".data")) {
                    isData = true;
                    continue;
                } else if (line.contains(".text")) {
                    isData = false;
                    continue;
                }

                if (isData) {
                    int colonIndex = line.indexOf(":");
                    String label = line.substring(0, colonIndex);
                    labels.put(label, dataAddressCounter);
                    String string = line.substring(line.indexOf("\"") + 1, line.lastIndexOf("\""));
                    dataWriter.println(String.format("0x%08x: %s", dataAddressCounter, string));
                    dataAddressCounter += string.length() + 1;
                } else if (line.trim().endsWith(":")) {
                    labels.put(line.trim().replace(":", ""), textAddressCounter);
                } else {
                    String[] elements = line.split(" ");
                    instructions.add( new Instruction(textAddressCounter, elements[0], Arrays.copyOfRange(elements, 1, elements.length)));
                    textAddressCounter += 4;
                }
            }

        } catch (Exception e) {
            e.printStackTrace();
        }

        for (int i = 0; i < instructions.size(); i++) {
            Instruction instruction = instructions.get(i);
            String[] operands = instruction.operands;
            int extraInstructions = 0;

            if (instruction.mnemonic.equals("li")) {
                instruction.mnemonic = "addiu";
                instruction.operands = new String[] {operands[0], "$zero,", operands[1]};

            } else if (instruction.mnemonic.equals("move")) {
                instruction.mnemonic = "addu";
                instruction.operands = new String[] {operands[0], "$zero,", operands[1]};

            } else if (instruction.mnemonic.equals("la")) {
                int address = labels.get(operands[1]);
                instruction.mnemonic = "lui";
                instruction.operands = new String[] {"$at,", String.valueOf(address >>> 16)};
                instructions.add(i + 1, new Instruction(instruction.address + 4, "ori", new String[] {operands[0], "$at,", String.valueOf(address & 0xFFFF)}));
                extraInstructions = 1;
            } else if (instruction.mnemonic.equals("rem")) {
                instruction.mnemonic = "addi";
                instruction.operands = new String[] {"$at,", "$zero,", operands[2]};
                instructions.add(i + 1, new Instruction(instruction.address + 4, "div", new String[] {operands[1], "$at"}));
                instructions.add(i + 2, new Instruction(instruction.address + 8, "mfhi", new String[] {operands[0].replace(",", "")}));
                extraInstructions = 2;
            }

            if (extraInstructions > 0) {
                for (int j = i + 1 + extraInstructions; j < instructions.size(); j++) {
                    instructions.get(j).address += 4 * extraInstructions;
                }
                for (String label : labels.keySet()) {
                    int labelAddress = labels.get(label);
                    if (labelAddress > instruction.address && labelAddress < DATA_ADDRESS) {
                        labels.put(label, labelAddress + 4 * extraInstructions);
                    }
                }
                textAddressCounter += 4 * extraInstructions;
                i += extraInstructions;
            }
        }

        ArrayList<String> binaryInstructions = new ArrayList<>();

        for (int i = 0; i < instructions.size(); i++) {
            Instruction instruction = instructions.get(i);
            String[] operands = new String[instruction.operands.length];
            for (int j = 0; j < operands.length; j++) {
                operands[j] = instruction.operands[j].replace(",", "");
            }

            String type = "";
            int opcode = 0, rs = 0, rt = 0, rd = 0, shamt = 0, funct = 0, immediate = 0, target = 0;

            if (instruction.mnemonic.equals("addu")) {
                type = "R";
                rd = registers.get(operands[0]);
                rs = registers.get(operands[1]);
                rt = registers.get(operands[2]);
                funct = 0b100001;
            } else if (instruction.mnemonic.equals("div")) {
                type = "R";
                rs = registers.get(operands[0]);
                rt = registers.get(operands[1]);
                funct = 0b011010;
            } else if (instruction.mnemonic.equals("mfhi")) {
                type = "R";
                rd = registers.get(operands[0]);
                funct = 0b010000;
            } else if (instruction.mnemonic.equals("syscall")) {
                type = "R";
                funct = 0b001100;
            } else if (instruction.mnemonic.equals("addi")) {
                type = "I";
                opcode = 0b001000;
                rt = registers.get(operands[0]);
                rs = registers.get(operands[1]);
                immediate = parseImmediate(operands[2]);
            } else if (instruction.mnemonic.equals("addiu")) {
                type = "I";
                opcode = 0b001001;
                rt = registers.get(operands[0]);
                rs = registers.get(operands[1]);
                immediate = parseImmediate(operands[2]);
            } else if (instruction.mnemonic.equals("ori")) {
                type = "I";
                opcode = 0b001101;
                rt = registers.get(operands[0]);
                rs = registers.get(operands[1]);
                immediate = parseImmediate(operands[2]);
            } else if (instruction.mnemonic.equals("lui")) {
                type = "I";
                opcode = 0b001111;
                rt = registers.get(operands[0]);
                immediate = parseImmediate(operands[1]);
            } else if (instruction.mnemonic.equals("beq")) {
                type = "I";
                opcode = 0b000100;
                rs = registers.get(operands[0]);
                rt = registers.get(operands[1]);
                immediate = (labels.get(operands[2]) - (instruction.address + 4)) / 4;
            } else if (instruction.mnemonic.equals("bne")) {
                type = "I";
                opcode = 0b000101;
                rs = registers.get(operands[0]);
                rt = registers.get(operands[1]);
                immediate = (labels.get(operands[2]) - (instruction.address + 4)) / 4;
            } else if (instruction.mnemonic.equals("j")) {
                type = "J";
                opcode = 0b000010;
                target = labels.get(operands[0]) >>> 2;
            } else {
                System.out.println("Unknown instruction: " + instruction.mnemonic);
                continue;
            }

            String binary = "";
            if (type.equals("R")) {
                binary = toBinary(opcode, 6) + toBinary(rs, 5) + toBinary(rt, 5) + toBinary(rd, 5) + toBinary(shamt, 5) + toBinary(funct, 6);
            } else if (type.equals("I")) {
                binary = toBinary(opcode, 6) + toBinary(rs, 5) + toBinary(rt, 5) + toBinary(immediate, 16);
            } else if (type.equals("J")) {
                binary = toBinary(opcode, 6) + toBinary(target, 26);
            }
            binaryInstructions.add(binary);
        }

        try (PrintWriter textWriter = new PrintWriter("./outputs/fizzbuzz.mhc-ascii.txt");
             FileOutputStream binWriter = new FileOutputStream("./outputs/fizzbuzz.mhc-bin.bin")) {
            for (String binary : binaryInstructions) {
                textWriter.println(binary);

                // little-endian, the same byte order MARS uses for its binary dump
                int word = Integer.parseUnsignedInt(binary, 2);
                binWriter.write(word & 0xFF);
                binWriter.write((word >>> 8) & 0xFF);
                binWriter.write((word >>> 16) & 0xFF);
                binWriter.write((word >>> 24) & 0xFF);
            }
        } catch (Exception e) {
            e.printStackTrace();
        }
    }

    public static int parseImmediate(String value) {
        if (value.equals("'\\n'")) {
            return 10;
        } else if (value.startsWith("'")) {
            return value.charAt(1);
        }
        return Integer.decode(value);
    }

    public static String toBinary(int value, int bits) {
        String binary = Integer.toBinaryString(value & ((1 << bits) - 1));
        while (binary.length() < bits) {
            binary = "0" + binary;
        }
        return binary;
    }
}


