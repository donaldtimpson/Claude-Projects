## Practice Midterm — Linear Equations, Matrix Algebra, and Determinants (Chapters 1–3)

*Practice for the Midterm · 100 points core + 5 points extra credit · No calculator. Show all reasoning; partial credit is given. Justify every "yes/no" answer with a theorem, a computation, or a counterexample. This practice test is deliberately longer than the midterm (which is sized for 3 hours), so that it touches every section.*

---

### Chapter 1 — Linear Equations (32 points)

**1. Existence and Uniqueness (6 points).** Consider the system

$$\begin{aligned} x_1 + 3x_2 - x_3 &= 2 \\ 2x_1 + 7x_2 + x_3 &= 5 \\ -x_1 - 2x_2 + hx_3 &= k \end{aligned}$$

Find all values of $h$ and $k$ for which the system has (a) a unique solution, (b) no solution, (c) infinitely many solutions.

[work]: # "2.8in"

**2. Solution Sets (9 points).** Let $A=\begin{bmatrix}1&-2&-1&3\\3&-6&-2&7\\-2&4&4&-8\end{bmatrix}$ and $\mathbf b=\begin{bmatrix}0\\1\\4\end{bmatrix}$.

(a) (3 pts) Write the solution set of $A\mathbf x=\mathbf 0$ in parametric vector form.

[work]: # "2.5in"

(b) (4 pts) Write the solution set of $A\mathbf x=\mathbf b$ in parametric vector form.

[work]: # "2.0in"

(c) (2 pts) Describe both solution sets geometrically and say how they are related.

[work]: # "0.9in"

**3. Span and Linear Independence (7 points).** Let $\mathbf w_1=\begin{bmatrix}1\\-2\\3\end{bmatrix}$, $\mathbf w_2=\begin{bmatrix}2\\-3\\4\end{bmatrix}$, $\mathbf w_3=\begin{bmatrix}0\\h\\-2\end{bmatrix}$.

(a) (3 pts) Find all values of $h$ for which $\{\mathbf w_1,\mathbf w_2,\mathbf w_3\}$ is linearly dependent.

[work]: # "2.2in"

(b) (2 pts) For that value of $h$, find a linear dependence relation among $\mathbf w_1,\mathbf w_2,\mathbf w_3$.

[work]: # "1.3in"

(c) (2 pts) For every other value of $h$, do $\mathbf w_1,\mathbf w_2,\mathbf w_3$ span $\mathbb R^3$? Justify.

[work]: # "0.9in"

**4. Linear Transformations (6 points).**

(a) (3 pts) Let $T:\mathbb R^2\to\mathbb R^2$ first reflect points through the line $x_2=-x_1$ and then perform a horizontal shear that leaves $\mathbf e_1$ fixed and sends $\mathbf e_2$ to $\mathbf e_2+2\mathbf e_1$. Find the standard matrix of $T$.

[work]: # "1.8in"

(b) (3 pts) Let $S:\mathbb R^3\to\mathbb R^3$ be defined by $S(x_1,x_2,x_3)=(x_1+2x_2-x_3,\;2x_1+3x_2+x_3,\;4x_1+7x_2-x_3)$. Is $S$ one-to-one? Is it onto $\mathbb R^3$? If it is not one-to-one, find a nonzero $\mathbf x$ with $S(\mathbf x)=\mathbf 0$.

[work]: # "2.5in"

**5. Balancing a Chemical Equation (4 points).** Boron sulfide reacts with water:

$$x_1\,\mathrm{B_2S_3} + x_2\,\mathrm{H_2O} \;\to\; x_3\,\mathrm{H_3BO_3} + x_4\,\mathrm{H_2S}$$

Set up the vector equation (one vector per molecule, counting B, S, H, O), solve the resulting homogeneous system, and give the balanced equation with the smallest positive whole-number coefficients.

[work]: # "2.8in"

### Chapter 2 — Matrix Algebra (38 points)

**6. Matrix Operations and Partitioned Matrices (6 points).**

(a) (2 pts) Let $A=\begin{bmatrix}1&2\\-1&0\end{bmatrix}$ and $B=\begin{bmatrix}3&1\\2&-1\end{bmatrix}$. Compute $AB$ and $BA$. Do $A$ and $B$ commute?

[work]: # "1.3in"

(b) (4 pts) Let $A$ be an invertible $p\times p$ matrix, $D$ an invertible $q\times q$ matrix, and $B$ a $p\times q$ matrix. Use block multiplication to find the inverse of $M=\begin{bmatrix}A&B\\0&D\end{bmatrix}$, and verify your answer.

[work]: # "2.8in"

**7. The Inverse of a Matrix (9 points).** Let $A=\begin{bmatrix}1&2&-1\\-2&-3&4\\1&3&2\end{bmatrix}$.

(a) (7 pts) Find $A^{-1}$ by row reducing $[\,A\ \ I\,]$.

[work]: # "4.0in"

(b) (2 pts) Use $A^{-1}$ to solve $A\mathbf x=\mathbf b$ for $\mathbf b=\begin{bmatrix}0\\1\\1\end{bmatrix}$.

[work]: # "1.3in"

**8. LU Factorization (8 points).** Let $A=\begin{bmatrix}2&1&-1\\4&5&1\\-2&5&6\end{bmatrix}$ and $\mathbf b=\begin{bmatrix}3\\9\\-1\end{bmatrix}$.

(a) (5 pts) Find an LU factorization of $A$, with $L$ unit lower triangular.

[work]: # "3.0in"

(b) (3 pts) Use the factorization to solve $A\mathbf x=\mathbf b$: first solve $L\mathbf y=\mathbf b$, then $U\mathbf x=\mathbf y$.

[work]: # "2.5in"

**9. Applications (6 points).**

(a) (3 pts) An economy has two sectors, Manufacturing and Agriculture. Producing one unit of manufacturing output consumes $0.5$ unit of manufacturing and $0.25$ unit of agriculture. Producing one unit of agricultural output consumes $0.2$ unit of manufacturing and $0.3$ unit of agriculture. Write the consumption matrix $C$, and find the production vector $\mathbf x$ that satisfies a final demand of $30$ units of manufacturing and $12$ units of agriculture.

[work]: # "2.8in"

(b) (3 pts) Find the $3\times3$ matrix that, acting on homogeneous coordinates, rotates points of $\mathbb R^2$ through $180^\circ$ **about the point $(3,1)$**. Use it to find the image of the point $(5,4)$.

[work]: # "2.5in"

**10. Subspaces, Dimension, and Rank (9 points).** The matrix $A$ is row equivalent to the echelon form $B$:

$$A=\begin{bmatrix}1&1&1&1&2\\2&3&1&4&5\\-1&0&-2&1&0\\0&2&-2&4&1\end{bmatrix}\sim B=\begin{bmatrix}1&1&1&1&2\\0&1&-1&2&1\\0&0&0&0&1\\0&0&0&0&0\end{bmatrix}$$

(a) (2 pts) Find a basis for $\operatorname{Col}A$.

[work]: # "1.0in"

(b) (3 pts) Find a basis for $\operatorname{Nul}A$.

[work]: # "2.1in"

(c) (2 pts) Find $\operatorname{rank}A$ and $\dim\operatorname{Nul}A$, and show that they agree with the Rank Theorem.

[work]: # "0.6in"

(d) (2 pts) Is $\mathbf u=\begin{bmatrix}-1\\-1\\1\\1\\0\end{bmatrix}$ in $\operatorname{Nul}A$? Is $\operatorname{Col}A=\mathbb R^4$? Justify.

[work]: # "1.0in"

### Chapter 3 — Determinants (14 points)

**11. Determinants (8 points).**

(a) (3 pts) Compute $\det\begin{bmatrix}1&4&0&-2\\0&3&0&0\\2&-1&5&6\\3&2&0&1\end{bmatrix}$ by cofactor expansion. Choose the row or column that makes the work shortest.

[work]: # "2.2in"

(b) (3 pts) Compute $\det\begin{bmatrix}2&-4&6\\1&-1&5\\-3&8&-6\end{bmatrix}$ by row reducing to echelon form.

[work]: # "1.8in"

(c) (2 pts) Let $A$ and $B$ be $4\times4$ matrices with $\det A=-2$ and $\det B=5$. Find $\det(-A)$, $\det(B^TA^{-1})$, and $\det(A^2B^{-1})$.

[work]: # "1.3in"

**12. Cramer's Rule and Volume (6 points).**

(a) (3 pts) Find the values of $s$ for which the system below has a unique solution, and use Cramer's rule to find that solution.

$$\begin{aligned} (s+2)\,x_1 + 3x_2 &= 4 \\ x_1 + s\,x_2 &= 2 \end{aligned}$$

[work]: # "3.0in"

(b) (3 pts) Find the volume of the parallelepiped with one vertex at the origin and adjacent vertices at $(1,-2,0)$, $(0,3,1)$, and $(2,1,4)$. Then find the volume of its image under the linear transformation with standard matrix $\begin{bmatrix}2&0&0\\0&1&0\\0&0&-3\end{bmatrix}$.

[work]: # "2.5in"

### Proofs and Concepts (16 points)

**13. Proofs (8 points).**

(a) (4 pts) Let $A$ be an $m\times n$ matrix. Prove that $\operatorname{Nul}A$ is a subspace of $\mathbb R^n$.

[work]: # "2.5in"

(b) (4 pts) Let $A$ be an invertible $n\times n$ matrix. Prove that $\det(A^{-1})=\dfrac{1}{\det A}$.

[work]: # "2.0in"

**14. True or False (8 points, 2 each).** State whether each statement is true or false, and justify: cite a theorem or definition if true, give a counterexample if false.

(a) If $A$ is a $3\times5$ matrix, then the transformation $\mathbf x\mapsto A\mathbf x$ is not one-to-one.

[work]: # "1.0in"

(b) If $A$ and $B$ are invertible $n\times n$ matrices, then $A+B$ is invertible.

[work]: # "1.0in"

(c) Every plane in $\mathbb R^3$ is a subspace of $\mathbb R^3$.

[work]: # "1.0in"

(d) If $A$ is a $3\times3$ matrix with $\det A=0$, then the columns of $A$ are linearly dependent.

[work]: # "1.0in"

### Extra Credit (5 points ••)

Let $A$ be an $n\times n$ matrix with integer entries and $\det A=\pm1$. Prove that $A^{-1}$ also has integer entries.

[work]: # "3.5in"

<!-- SOLUTIONS -->

## Answer Key — Practice Midterm

**1.** Row reduce the augmented matrix ($R_2-2R_1$, $R_3+R_1$; then $R_3-R_2$):

$$\begin{bmatrix}1&3&-1&2\\2&7&1&5\\-1&-2&h&k\end{bmatrix}\sim\begin{bmatrix}1&3&-1&2\\0&1&3&1\\0&1&h-1&k+2\end{bmatrix}\sim\begin{bmatrix}1&3&-1&2\\0&1&3&1\\0&0&h-4&k+1\end{bmatrix}.$$

(a) **Unique solution** when $h\neq4$ (any $k$): every column of the coefficient matrix is then a pivot column.

(b) **No solution** when $h=4$ and $k\neq-1$: row 3 reads $0=k+1\neq0$.

(c) **Infinitely many solutions** when $h=4$ and $k=-1$: the system is consistent and $x_3$ is free.

**2.** (a) Row reduce $[\,A\ \ \mathbf 0\,]$ ($R_2-3R_1$, $R_3+2R_1$; then $R_3-2R_2$; then $\tfrac12R_3$; then $R_2+2R_3$, $R_1-3R_3$; then $R_1+R_2$):

$$\begin{bmatrix}1&-2&-1&3\\3&-6&-2&7\\-2&4&4&-8\end{bmatrix}\sim\begin{bmatrix}1&-2&-1&3\\0&0&1&-2\\0&0&2&-2\end{bmatrix}\sim\begin{bmatrix}1&-2&-1&3\\0&0&1&-2\\0&0&0&2\end{bmatrix}\sim\begin{bmatrix}1&-2&0&0\\0&0&1&0\\0&0&0&1\end{bmatrix}.$$

So $x_1=2x_2$, $x_3=0$, $x_4=0$, with $x_2$ free: $\mathbf x=x_2\begin{bmatrix}2\\1\\0\\0\end{bmatrix}$.

(b) The same row operations on $[\,A\ \ \mathbf b\,]$ carry the last column $(0,1,4)\to(0,1,4)\to(0,1,2)\to(0,1,1)\to(-3,3,1)\to(0,3,1)$:

$$[\,A\ \ \mathbf b\,]\sim\begin{bmatrix}1&-2&0&0&0\\0&0&1&0&3\\0&0&0&1&1\end{bmatrix}.$$

So $x_1=2x_2$, $x_3=3$, $x_4=1$:

$$\mathbf x=\begin{bmatrix}0\\0\\3\\1\end{bmatrix}+x_2\begin{bmatrix}2\\1\\0\\0\end{bmatrix}.$$

Check: $A(0,0,3,1)=(-3+3,\;-6+7,\;12-8)=(0,1,4)$.

(c) The solution set of $A\mathbf x=\mathbf 0$ is a line through the origin in $\mathbb R^4$, spanned by $(2,1,0,0)$. The solution set of $A\mathbf x=\mathbf b$ is the parallel line through $\mathbf p=(0,0,3,1)$: it is the first line translated by $\mathbf p$ (Theorem 6 of §1.5).

**3.** (a) Row reduce $[\,\mathbf w_1\ \mathbf w_2\ \mathbf w_3\,]$ ($R_2+2R_1$, $R_3-3R_1$; then $R_3+2R_2$):

$$\begin{bmatrix}1&2&0\\-2&-3&h\\3&4&-2\end{bmatrix}\sim\begin{bmatrix}1&2&0\\0&1&h\\0&-2&-2\end{bmatrix}\sim\begin{bmatrix}1&2&0\\0&1&h\\0&0&2h-2\end{bmatrix}.$$

The set is dependent exactly when column 3 is not a pivot column: $2h-2=0$, so **$h=1$**.

(b) With $h=1$: $\begin{bmatrix}1&2&0\\0&1&1\\0&0&0\end{bmatrix}\sim\begin{bmatrix}1&0&-2\\0&1&1\\0&0&0\end{bmatrix}$, so $c_1=2c_3$, $c_2=-c_3$. Taking $c_3=1$:

$$2\mathbf w_1-\mathbf w_2+\mathbf w_3=\mathbf 0.$$

Check: $2(1,-2,3)-(2,-3,4)+(0,1,-2)=(0,0,0)$.

(c) **Yes.** For $h\neq1$ the matrix $[\,\mathbf w_1\ \mathbf w_2\ \mathbf w_3\,]$ has a pivot in every row, so its columns span $\mathbb R^3$ (Theorem 4 of §1.4). (Equivalently, three independent vectors in $\mathbb R^3$ make the square matrix invertible, by the Invertible Matrix Theorem.)

**4.** (a) Reflection through $x_2=-x_1$ sends $\mathbf e_1\mapsto-\mathbf e_2$ and $\mathbf e_2\mapsto-\mathbf e_1$. The shear then sends $-\mathbf e_2\mapsto-(\mathbf e_2+2\mathbf e_1)=\begin{bmatrix}-2\\-1\end{bmatrix}$ and $-\mathbf e_1\mapsto-\mathbf e_1=\begin{bmatrix}-1\\0\end{bmatrix}$. So

$$A=\begin{bmatrix}-2&-1\\-1&0\end{bmatrix}=\begin{bmatrix}1&2\\0&1\end{bmatrix}\begin{bmatrix}0&-1\\-1&0\end{bmatrix}.$$

(b) The standard matrix is $\begin{bmatrix}1&2&-1\\2&3&1\\4&7&-1\end{bmatrix}$. Row reduce ($R_2-2R_1$, $R_3-4R_1$; then $R_3-R_2$; then $-R_2$, $R_1-2R_2$):

$$\begin{bmatrix}1&2&-1\\2&3&1\\4&7&-1\end{bmatrix}\sim\begin{bmatrix}1&2&-1\\0&-1&3\\0&-1&3\end{bmatrix}\sim\begin{bmatrix}1&0&5\\0&1&-3\\0&0&0\end{bmatrix}.$$

**Not one-to-one:** $x_3$ is free, so $S(\mathbf x)=\mathbf 0$ has nontrivial solutions (Theorem 11 of §1.9); taking $x_3=1$ gives $\mathbf x=(-5,3,1)$. Check: $S(-5,3,1)=(-5+6-1,\;-10+9+1,\;-20+21-1)=(0,0,0)$. **Not onto:** there is no pivot in row 3, so the columns do not span $\mathbb R^3$ (Theorem 12 of §1.9). (For a square matrix, one-to-one and onto stand or fall together, by the Invertible Matrix Theorem.)

**5.** Vectors (B, S, H, O): $\mathrm{B_2S_3}=(2,3,0,0)$, $\mathrm{H_2O}=(0,0,2,1)$, $\mathrm{H_3BO_3}=(1,0,3,3)$, $\mathrm{H_2S}=(0,1,2,0)$. The equation $x_1(2,3,0,0)+x_2(0,0,2,1)=x_3(1,0,3,3)+x_4(0,1,2,0)$ gives the homogeneous system

$$\begin{bmatrix}2&0&-1&0\\3&0&0&-1\\0&2&-3&-2\\0&1&-3&0\end{bmatrix}\mathbf x=\mathbf 0,\qquad\text{which reduces to}\qquad\begin{bmatrix}1&0&0&-\tfrac13\\0&1&0&-2\\0&0&1&-\tfrac23\\0&0&0&0\end{bmatrix}.$$

So $x_1=\tfrac13x_4$, $x_2=2x_4$, $x_3=\tfrac23x_4$. Taking $x_4=3$ gives $(1,6,2,3)$:

$$\mathrm{B_2S_3}+6\,\mathrm{H_2O}\to2\,\mathrm{H_3BO_3}+3\,\mathrm{H_2S}.$$

Check: B $2=2$; S $3=3$; H $12=6+6$; O $6=6$.

**6.** (a) $AB=\begin{bmatrix}1&2\\-1&0\end{bmatrix}\begin{bmatrix}3&1\\2&-1\end{bmatrix}=\begin{bmatrix}7&-1\\-3&-1\end{bmatrix}$ and $BA=\begin{bmatrix}3&1\\2&-1\end{bmatrix}\begin{bmatrix}1&2\\-1&0\end{bmatrix}=\begin{bmatrix}2&6\\3&4\end{bmatrix}$. Since $AB\neq BA$, they do **not** commute.

(b) Seek $N=\begin{bmatrix}P&Q\\R&S\end{bmatrix}$ with $MN=I$. Block multiplication gives

$$AP+BR=I_p,\qquad AQ+BS=0,\qquad DR=0,\qquad DS=I_q.$$

Since $D$ is invertible, $R=D^{-1}0=0$ and $S=D^{-1}$. Then $AP=I_p$ gives $P=A^{-1}$, and $AQ=-BD^{-1}$ gives $Q=-A^{-1}BD^{-1}$:

$$M^{-1}=\begin{bmatrix}A^{-1}&-A^{-1}BD^{-1}\\0&D^{-1}\end{bmatrix}.$$

Verify:

$$\begin{bmatrix}A&B\\0&D\end{bmatrix}\begin{bmatrix}A^{-1}&-A^{-1}BD^{-1}\\0&D^{-1}\end{bmatrix}=\begin{bmatrix}I_p&-BD^{-1}+BD^{-1}\\0&I_q\end{bmatrix}=I,$$

$$\begin{bmatrix}A^{-1}&-A^{-1}BD^{-1}\\0&D^{-1}\end{bmatrix}\begin{bmatrix}A&B\\0&D\end{bmatrix}=\begin{bmatrix}I_p&A^{-1}B-A^{-1}B\\0&I_q\end{bmatrix}=I.$$

**7.** (a) Row reduce $[\,A\ \ I\,]$ ($R_2+2R_1$, $R_3-R_1$; then $R_3-R_2$; then $R_1+R_3$, $R_2-2R_3$; then $R_1-2R_2$):

$$\left[\begin{array}{ccc|ccc}1&2&-1&1&0&0\\-2&-3&4&0&1&0\\1&3&2&0&0&1\end{array}\right]\sim\left[\begin{array}{ccc|ccc}1&2&-1&1&0&0\\0&1&2&2&1&0\\0&0&1&-3&-1&1\end{array}\right]\sim\left[\begin{array}{ccc|ccc}1&0&0&-18&-7&5\\0&1&0&8&3&-2\\0&0&1&-3&-1&1\end{array}\right]$$

$$A^{-1}=\begin{bmatrix}-18&-7&5\\8&3&-2\\-3&-1&1\end{bmatrix}.$$

(b) $\mathbf x=A^{-1}\mathbf b=\begin{bmatrix}-18&-7&5\\8&3&-2\\-3&-1&1\end{bmatrix}\begin{bmatrix}0\\1\\1\end{bmatrix}=\begin{bmatrix}-2\\1\\0\end{bmatrix}$. Check: $A(-2,1,0)=(-2+2,\;4-3,\;-2+3)=(0,1,1)$.

**8.** (a) Reduce $A$ to echelon form with row replacements only ($R_2-2R_1$, $R_3+R_1$; then $R_3-2R_2$):

$$\begin{bmatrix}2&1&-1\\4&5&1\\-2&5&6\end{bmatrix}\sim\begin{bmatrix}2&1&-1\\0&3&3\\0&6&5\end{bmatrix}\sim\begin{bmatrix}2&1&-1\\0&3&3\\0&0&-1\end{bmatrix}=U.$$

Dividing column 1 of $A$ by its pivot $2$ gives $(1,2,-1)$, and dividing $(3,6)$ by the pivot $3$ gives $(1,2)$:

$$L=\begin{bmatrix}1&0&0\\2&1&0\\-1&2&1\end{bmatrix},\qquad U=\begin{bmatrix}2&1&-1\\0&3&3\\0&0&-1\end{bmatrix}.$$

(b) $L\mathbf y=\mathbf b$ by forward substitution: $y_1=3$, $y_2=9-2y_1=3$, $y_3=-1+y_1-2y_2=-1+3-6=-4$. So $\mathbf y=(3,3,-4)$.

$U\mathbf x=\mathbf y$ by back substitution: $-x_3=-4\Rightarrow x_3=4$; $3x_2+3x_3=3\Rightarrow x_2=-3$; $2x_1+x_2-x_3=3\Rightarrow 2x_1=3+3+4\Rightarrow x_1=5$.

$$\mathbf x=\begin{bmatrix}5\\-3\\4\end{bmatrix}.\qquad\text{Check: }A\mathbf x=(10-3-4,\;20-15+4,\;-10-15+24)=(3,9,-1).$$

**9.** (a) Column $j$ holds the inputs needed per unit of sector $j$'s output:

$$C=\begin{bmatrix}0.5&0.2\\0.25&0.3\end{bmatrix},\qquad I-C=\begin{bmatrix}0.5&-0.2\\-0.25&0.7\end{bmatrix},\qquad\det(I-C)=0.35-0.05=0.3.$$

$$\mathbf x=(I-C)^{-1}\mathbf d=\frac1{0.3}\begin{bmatrix}0.7&0.2\\0.25&0.5\end{bmatrix}\begin{bmatrix}30\\12\end{bmatrix}=\frac1{0.3}\begin{bmatrix}23.4\\13.5\end{bmatrix}=\begin{bmatrix}78\\45\end{bmatrix}.$$

Manufacturing must produce $78$ units and Agriculture $45$. Check: $C\mathbf x=(39+9,\;19.5+13.5)=(48,33)$, and $\mathbf x-C\mathbf x=(30,12)$.

(b) A $180^\circ$ rotation about the origin is $-I_2$. Translate $(3,1)$ to the origin, rotate, and translate back; matrices act right to left:

$$\begin{bmatrix}1&0&3\\0&1&1\\0&0&1\end{bmatrix}\begin{bmatrix}-1&0&0\\0&-1&0\\0&0&1\end{bmatrix}\begin{bmatrix}1&0&-3\\0&1&-1\\0&0&1\end{bmatrix}=\begin{bmatrix}-1&0&6\\0&-1&2\\0&0&1\end{bmatrix}.$$

$\begin{bmatrix}-1&0&6\\0&-1&2\\0&0&1\end{bmatrix}\begin{bmatrix}5\\4\\1\end{bmatrix}=\begin{bmatrix}1\\-2\\1\end{bmatrix}$, so the image is $(1,-2)$. Check: $(5,4)$ sits at $(2,3)$ relative to $(3,1)$; a half turn gives $(-2,-3)$; adding back $(3,1)$ gives $(1,-2)$.

**10.** (a) The pivots of $B$ are in columns 1, 2, and 5, so the pivot columns **of $A$** form a basis for $\operatorname{Col}A$:

$$\left\{\begin{bmatrix}1\\2\\-1\\0\end{bmatrix},\ \begin{bmatrix}1\\3\\0\\2\end{bmatrix},\ \begin{bmatrix}2\\5\\0\\1\end{bmatrix}\right\}.$$

(b) Finish reducing $B$ to reduced echelon form ($R_1-2R_3$, $R_2-R_3$; then $R_1-R_2$):

$$B\sim\begin{bmatrix}1&0&2&-1&0\\0&1&-1&2&0\\0&0&0&0&1\\0&0&0&0&0\end{bmatrix}.$$

So $x_1=-2x_3+x_4$, $x_2=x_3-2x_4$, $x_5=0$, with $x_3,x_4$ free:

$$\mathbf x=x_3\begin{bmatrix}-2\\1\\1\\0\\0\end{bmatrix}+x_4\begin{bmatrix}1\\-2\\0\\1\\0\end{bmatrix},\qquad\text{basis for }\operatorname{Nul}A:\ \left\{\begin{bmatrix}-2\\1\\1\\0\\0\end{bmatrix},\ \begin{bmatrix}1\\-2\\0\\1\\0\end{bmatrix}\right\}.$$

(c) $\operatorname{rank}A=3$ (three pivot columns) and $\dim\operatorname{Nul}A=2$ (two free variables). Rank Theorem: $3+2=5$, the number of columns of $A$.

(d) **Yes**, $\mathbf u$ is in $\operatorname{Nul}A$: $\mathbf u$ is the sum of the two basis vectors from (b) ($x_3=x_4=1$). Directly: $A\mathbf u=(-1-1+1+1,\;-2-3+1+4,\;1-2+1,\;-2-2+4)=\mathbf 0$. **No**, $\operatorname{Col}A\neq\mathbb R^4$: it has dimension $3$ ($B$ has no pivot in row 4).

**11.** (a) Row 2 has a single nonzero entry, $a_{22}=3$. Expand across row 2:

$$\det=3\cdot(-1)^{2+2}\det\begin{bmatrix}1&0&-2\\2&5&6\\3&0&1\end{bmatrix}.$$

In the $3\times3$, column 2 has a single nonzero entry, $5$, in position $(2,2)$: $5\cdot(-1)^{2+2}\det\begin{bmatrix}1&-2\\3&1\end{bmatrix}=5(1+6)=35$. So $\det=3(35)=105$.

(b) Factor $2$ out of row 1 (scaling a row scales the determinant), then use row replacements, which do not change it ($R_2-R_1$, $R_3+3R_1$; then $R_3-2R_2$):

$$\det\begin{bmatrix}2&-4&6\\1&-1&5\\-3&8&-6\end{bmatrix}=2\det\begin{bmatrix}1&-2&3\\1&-1&5\\-3&8&-6\end{bmatrix}=2\det\begin{bmatrix}1&-2&3\\0&1&2\\0&2&3\end{bmatrix}=2\det\begin{bmatrix}1&-2&3\\0&1&2\\0&0&-1\end{bmatrix}.$$

The determinant of a triangular matrix is the product of its diagonal entries: $2\cdot1(1)(-1)=-2$.

(c) $\det(-A)=(-1)^4\det A=-2$.

$\det(B^TA^{-1})=\det(B^T)\det(A^{-1})=\det B\cdot\dfrac1{\det A}=\dfrac5{-2}=-\dfrac52$.

$\det(A^2B^{-1})=(\det A)^2\cdot\dfrac1{\det B}=\dfrac45$.

**12.** (a) $\det A=\det\begin{bmatrix}s+2&3\\1&s\end{bmatrix}=s^2+2s-3=(s+3)(s-1)$. The system has a unique solution iff $\det A\neq0$, i.e. **$s\neq-3$ and $s\neq1$**. For those $s$,

$$x_1=\frac{\det\begin{bmatrix}4&3\\2&s\end{bmatrix}}{(s+3)(s-1)}=\frac{4s-6}{(s+3)(s-1)},\qquad x_2=\frac{\det\begin{bmatrix}s+2&4\\1&2\end{bmatrix}}{(s+3)(s-1)}=\frac{2s}{(s+3)(s-1)}.$$

(b) The volume is $|\det|$ of the matrix whose columns are the three edge vectors (Theorem 9 of §3.3). Expanding down column 1:

$$\det\begin{bmatrix}1&0&2\\-2&3&1\\0&1&4\end{bmatrix}=1(12-1)-(-2)(0-2)+0=11-4=7,$$

so the volume is $7$. The image has volume $|\det T|\cdot7=|2\cdot1\cdot(-3)|\cdot7=42$ (Theorem 10 of §3.3).

**13.** (a) Check the three conditions of a subspace.

1. $\mathbf 0$ is in $\operatorname{Nul}A$, since $A\mathbf 0=\mathbf 0$.
2. If $\mathbf u,\mathbf v$ are in $\operatorname{Nul}A$, then $A(\mathbf u+\mathbf v)=A\mathbf u+A\mathbf v=\mathbf 0+\mathbf 0=\mathbf 0$, so $\mathbf u+\mathbf v$ is in $\operatorname{Nul}A$.
3. If $\mathbf u$ is in $\operatorname{Nul}A$ and $c$ is a scalar, then $A(c\mathbf u)=c(A\mathbf u)=c\mathbf 0=\mathbf 0$, so $c\mathbf u$ is in $\operatorname{Nul}A$.

$\operatorname{Nul}A$ is a set of vectors in $\mathbb R^n$ (each solution has one entry per column of $A$), so it is a subspace of $\mathbb R^n$. $\blacksquare$

(b) Take determinants of both sides of $AA^{-1}=I$. By the multiplicative property,

$$\det A\cdot\det(A^{-1})=\det I=1.$$

Since $A$ is invertible, $\det A\neq0$, so we may divide: $\det(A^{-1})=\dfrac1{\det A}$. $\blacksquare$

**14.** (a) **True.** The $5$ columns of $A$ are vectors in $\mathbb R^3$, and more vectors than entries forces dependence (Theorem 8 of §1.7). So $A\mathbf x=\mathbf 0$ has a nontrivial solution and the map is not one-to-one (Theorem 12 of §1.9).

(b) **False.** $A=I_2$ and $B=-I_2$ are invertible, but $A+B=0$ is not.

(c) **False.** A subspace must contain $\mathbf 0$. The plane $x_3=1$ does not.

(d) **True.** $\det A=0$ means $A$ is not invertible (Theorem 4 of §3.2), and by the Invertible Matrix Theorem the columns of a non-invertible square matrix are linearly dependent.

### Extra Credit

By the inverse formula (Theorem 8 of §3.3),

$$A^{-1}=\frac1{\det A}\operatorname{adj}A,$$

where $\operatorname{adj}A$ is the transpose of the matrix of cofactors $C_{ij}=(-1)^{i+j}\det A_{ij}$. Each $A_{ij}$ has integer entries, and a determinant is built from the entries by only adding, subtracting, and multiplying, so each cofactor $C_{ij}$ is an integer. Hence $\operatorname{adj}A$ has integer entries. Dividing by $\det A=\pm1$ only changes signs, so $A^{-1}=\pm\operatorname{adj}A$ has integer entries. $\blacksquare$
