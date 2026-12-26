package com.codingame.game;

import java.util.Scanner;

public class FirstLegalBot {
    public static void main(String[] args) {
        Scanner sc = new Scanner(System.in);
        int n = sc.nextInt();
        sc.nextInt();
        while (sc.hasNextInt()) {
            for (int i = 0; i < 11; i++) sc.nextInt();
            for (int i = 0; i < 2 * n; i++) sc.nextInt();
            for (int i = 0; i < n; i++) sc.next();
            int count = sc.nextInt();
            int fx = 0, fy = 0;
            for (int i = 0; i < count; i++) {
                int vx = sc.nextInt();
                int vy = sc.nextInt();
                if (i == 0) {
                    fx = vx;
                    fy = vy;
                }
            }
            System.out.println(fx + " " + fy + " H");
            System.out.flush();
        }
    }
}
